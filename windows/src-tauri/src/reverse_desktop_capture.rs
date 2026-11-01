//! Thread-owned primary-display GPU capture; returns bounded BGRA pixels only.
#[cfg(windows)]mod native {
    use windows::{core::Interface,Win32::{Foundation::HMODULE,Graphics::{Direct3D::{D3D_DRIVER_TYPE_HARDWARE,D3D_FEATURE_LEVEL_11_0},Direct3D11::*,Dxgi::{*,Common::*}}}};
    pub struct Capture {device:ID3D11Device,context:ID3D11DeviceContext,dup:IDXGIOutputDuplication,staging:Option<ID3D11Texture2D>,width:u32,height:u32,latest:Vec<u8>}
    struct Acquired<'a>(&'a IDXGIOutputDuplication);
    impl Drop for Acquired<'_>{fn drop(&mut self){unsafe{let _=self.0.ReleaseFrame();}}}
    struct Mapped<'a>(&'a ID3D11DeviceContext,&'a ID3D11Texture2D);
    impl Drop for Mapped<'_>{fn drop(&mut self){unsafe{self.0.Unmap(self.1,0);}}}
    impl Capture {
        pub fn new()->Result<Self,String>{(unsafe{Self::create()}).map_err(|_|"GPU画面采集不可用".into())}
        unsafe fn create()->windows::core::Result<Self>{unsafe{
            let(mut device,mut context)=(None,None);
            D3D11CreateDevice(None,D3D_DRIVER_TYPE_HARDWARE,HMODULE::default(),D3D11_CREATE_DEVICE_BGRA_SUPPORT,Some(&[D3D_FEATURE_LEVEL_11_0]),D3D11_SDK_VERSION,Some(&mut device),None,Some(&mut context))?;
            let device=device.unwrap();let context=context.unwrap();let dxgi:IDXGIDevice=device.cast()?;let adapter=dxgi.GetAdapter()?;
            for i in 0..16{let Ok(output)=adapter.EnumOutputs(i)else{break};let desc=output.GetDesc()?;
                if !desc.AttachedToDesktop.as_bool() || desc.DesktopCoordinates.left!=0 || desc.DesktopCoordinates.top!=0 || desc.Rotation!=DXGI_MODE_ROTATION_IDENTITY{continue}
                let(width,height)=((desc.DesktopCoordinates.right-desc.DesktopCoordinates.left)as u32,(desc.DesktopCoordinates.bottom-desc.DesktopCoordinates.top)as u32);
                if width==0 || height==0 || width>8192 || height>8192 || width as u64*height as u64>16_000_000{break}
                let output:IDXGIOutput1=output.cast()?;let dup=output.DuplicateOutput(&device)?;
                return Ok(Self{device,context,dup,staging:None,width,height,latest:vec![]});
            }Err(windows::core::Error::from_thread())
        }}
        pub fn invalidate(&mut self){self.latest.clear();}
        pub fn pixels(&mut self,left:i32,top:i32,width:u32,height:u32)->Result<Option<Vec<u8>>,String>{
            (unsafe{self.read(left,top,width,height)}).map_err(|_|"GPU画面已失效".into())
        }
        unsafe fn read(&mut self,left:i32,top:i32,width:u32,height:u32)->windows::core::Result<Option<Vec<u8>>>{unsafe{
            if left<0 || top<0 || width==0 || height==0 || left as u64+width as u64>self.width as u64 || top as u64+height as u64>self.height as u64{return Err(windows::core::Error::from_thread())}
            let mut info=DXGI_OUTDUPL_FRAME_INFO::default();let mut resource=None;
            match self.dup.AcquireNextFrame(if self.latest.is_empty(){16}else{0},&mut info,&mut resource){
                Ok(())=>{
                    let _acquired=Acquired(&self.dup);
                    // Pointer-only updates have no new desktop pixels, especially after cache invalidation.
                    if info.LastPresentTime==0{return self.cached_crop(left,top,width,height)}
                    let source:ID3D11Texture2D=resource.ok_or_else(windows::core::Error::from_thread)?.cast()?;
                    let mut desc=D3D11_TEXTURE2D_DESC::default();source.GetDesc(&mut desc);
                    if desc.Width!=self.width || desc.Height!=self.height || desc.Format!=DXGI_FORMAT_B8G8R8A8_UNORM{return Err(windows::core::Error::from_thread())}
                    if self.staging.is_none(){desc.Usage=D3D11_USAGE_STAGING;desc.BindFlags=0;desc.CPUAccessFlags=D3D11_CPU_ACCESS_READ.0 as u32;desc.MiscFlags=0;self.device.CreateTexture2D(&desc,None,Some(&mut self.staging))?;}
                    let staging=self.staging.as_ref().unwrap();self.context.CopyResource(staging,&source);
                    let mut mapped=D3D11_MAPPED_SUBRESOURCE::default();self.context.Map(staging,0,D3D11_MAP_READ,0,Some(&mut mapped))?;let _mapped=Mapped(&self.context,staging);
                    let row=self.width as usize*4;if mapped.pData.is_null() || (mapped.RowPitch as usize)<row{return Err(windows::core::Error::from_thread())}
                    self.latest.resize(row*self.height as usize,0);
                    for y in 0..self.height as usize{let source=std::slice::from_raw_parts(mapped.pData.cast::<u8>().add(y*mapped.RowPitch as usize),row);self.latest[y*row..(y+1)*row].copy_from_slice(source);}
                },
                Err(e)if e.code()==DXGI_ERROR_WAIT_TIMEOUT=>{},
                Err(e)=>return Err(e)
            }
            self.cached_crop(left,top,width,height)
        }}
        fn cached_crop(&self,left:i32,top:i32,width:u32,height:u32)->windows::core::Result<Option<Vec<u8>>>{
            if self.latest.is_empty(){return Ok(None)}
            let row=width as usize*4;let mut cropped=vec![0u8;row*height as usize];
            for y in 0..height as usize{let offset=((top as usize+y)*self.width as usize+left as usize)*4;cropped[y*row..(y+1)*row].copy_from_slice(&self.latest[offset..offset+row]);}
            Ok(Some(cropped))
        }
    }
}
#[cfg(windows)]pub use native::Capture;
