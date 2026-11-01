//! Thread-owned Windows JPEG encoder. No screen, session, UI or filesystem access.
#[cfg(windows)]
mod native {
    use windows::{core::{w,PWSTR},Win32::{Graphics::Imaging::*,System::{Com::{CoCreateInstance,CoInitializeEx,CoUninitialize,CLSCTX_INPROC_SERVER,COINIT_MULTITHREADED,STREAM_SEEK_END,STREAM_SEEK_SET,StructuredStorage::PROPBAG2},Variant::{VARIANT,VT_R4,VT_UI1}},UI::Shell::SHCreateMemStream}};

    pub struct Encoder {factory:Option<IWICImagingFactory>}
    impl Encoder {
        pub fn new()->Result<Self,String>{unsafe{
            CoInitializeEx(None,COINIT_MULTITHREADED).ok().map_err(|_|"电脑图像服务无法初始化")?;
            match CoCreateInstance(&CLSID_WICImagingFactory,None,CLSCTX_INPROC_SERVER){
                Ok(factory)=>Ok(Self{factory:Some(factory)}),
                Err(_)=>{CoUninitialize();Err("电脑JPEG编码器不可用".into())}
            }
        }}
        pub fn encode(&self,bgr:&[u8],width:u16,height:u16,quality:u8,sharp_color:bool)->Result<Vec<u8>,String>{
            self.encode_resized(bgr,width as u32,height as u32,width,height,quality,sharp_color)
        }
        pub fn encode_resized(&self,bgr:&[u8],source_width:u32,source_height:u32,width:u16,height:u16,quality:u8,sharp_color:bool)->Result<Vec<u8>,String>{
            self.encode_pixels(bgr,source_width,source_height,width,height,quality,sharp_color,3)
        }
        pub fn encode_bgra_resized(&self,bgra:&[u8],source_width:u32,source_height:u32,width:u16,height:u16,quality:u8,sharp_color:bool)->Result<Vec<u8>,String>{
            self.encode_pixels(bgra,source_width,source_height,width,height,quality,sharp_color,4)
        }
        fn encode_pixels(&self,bgr:&[u8],source_width:u32,source_height:u32,width:u16,height:u16,quality:u8,sharp_color:bool,bpp:usize)->Result<Vec<u8>,String>{
            if source_width==0 || source_height==0 || source_width>8192 || source_height>8192 || source_width as u64*source_height as u64>16_000_000 || width==0 || height==0 || width>1920 || height>1920 || bgr.len()!=source_width as usize*source_height as usize*bpp || quality>100{return Err("电脑图像参数无效".into())}
            let encode=||->windows::core::Result<Vec<u8>>{unsafe{
                let stream=SHCreateMemStream(None).ok_or_else(windows::core::Error::from_thread)?;
                let encoder=self.factory.as_ref().unwrap().CreateEncoder(&GUID_ContainerFormatJpeg,std::ptr::null())?;
                encoder.Initialize(&stream,WICBitmapEncoderNoCache)?;
                let(mut frame,mut options)=(None,None);encoder.CreateNewFrame(&mut frame,&mut options)?;
                let options=options.unwrap();
                let properties=[
                    PROPBAG2{pstrName:PWSTR(w!("ImageQuality").as_ptr().cast_mut()),vt:VT_R4,..Default::default()},
                    PROPBAG2{pstrName:PWSTR(w!("JpegYCrCbSubsampling").as_ptr().cast_mut()),vt:VT_UI1,..Default::default()}
                ];
                let values=[VARIANT::from(quality as f32/100.0),VARIANT::from(if sharp_color{WICJpegYCrCbSubsampling444.0 as u8}else{WICJpegYCrCbSubsampling420.0 as u8})];
                options.Write(2,properties.as_ptr(),values.as_ptr())?;
                let frame=frame.unwrap();frame.Initialize(&options)?;frame.SetSize(width as u32,height as u32)?;
                let mut format=GUID_WICPixelFormat24bppBGR;frame.SetPixelFormat(&mut format)?;
                if format!=GUID_WICPixelFormat24bppBGR{return Err(windows::core::Error::from_thread())}
                if source_width==width as u32 && source_height==height as u32 && bpp==3{frame.WritePixels(height as u32,width as u32*3,bgr)?;}
                else{
                    let factory=self.factory.as_ref().unwrap();let format=if bpp==4{GUID_WICPixelFormat32bppBGR}else{GUID_WICPixelFormat24bppBGR};let bitmap=factory.CreateBitmapFromMemory(source_width,source_height,&format,source_width*bpp as u32,bgr)?;
                    let converter=factory.CreateFormatConverter()?;converter.Initialize(&bitmap,&GUID_WICPixelFormat24bppBGR,WICBitmapDitherTypeNone,None,0.0,WICBitmapPaletteTypeCustom)?;
                    let scaler=factory.CreateBitmapScaler()?;scaler.Initialize(&converter,width as u32,height as u32,WICBitmapInterpolationModeFant)?;
                    frame.WriteSource(&scaler,std::ptr::null())?;
                }
                frame.Commit()?;encoder.Commit()?;
                let mut size=0;stream.Seek(0,STREAM_SEEK_END,Some(&mut size))?;
                if !(4..=16*1024*1024).contains(&size){return Err(windows::core::Error::from_thread())}
                stream.Seek(0,STREAM_SEEK_SET,None)?;let mut output=vec![0u8;size as usize];let mut read=0;
                stream.Read(output.as_mut_ptr().cast(),output.len()as u32,Some(&mut read)).ok()?;
                if read as usize!=output.len(){return Err(windows::core::Error::from_thread())}Ok(output)
            }};
            encode().map_err(|_|"电脑图像编码失败".into())
        }
    }
    impl Drop for Encoder {fn drop(&mut self){drop(self.factory.take());unsafe{CoUninitialize();}}}
}
#[cfg(windows)]pub use native::Encoder;

#[cfg(all(test,windows))]mod tests {
    use super::*;
    #[test]fn native_jpeg_preserves_dimensions_and_bgr_colors(){
        let encoder=Encoder::new().unwrap();let mut bgr=vec![0u8;64*32*3];for p in bgr.chunks_exact_mut(3){p.copy_from_slice(&[10,30,240])}
        let jpeg=encoder.encode(&bgr,64,32,88,true).unwrap();let image=image::load_from_memory(&jpeg).unwrap().to_rgb8();assert_eq!(image.dimensions(),(64,32));let p=image.get_pixel(32,16);assert!(p[0]>220 && p[2]<30);
        assert!(encoder.encode(&bgr[..3],64,32,88,true).is_err());
        let jpeg=encoder.encode_resized(&bgr,64,32,31,17,88,true).unwrap();let scaled=image::load_from_memory(&jpeg).unwrap().to_rgb8();assert_eq!(scaled.dimensions(),(31,17));assert!(scaled.get_pixel(15,8)[0]>220);
        assert!(encoder.encode_resized(&bgr,8192,8192,31,17,88,true).is_err());
        let mut bgra=vec![];for p in bgr.chunks_exact(3){bgra.extend_from_slice(&[p[0],p[1],p[2],0]);}
        let jpeg=encoder.encode_bgra_resized(&bgra,64,32,31,17,88,true).unwrap();let scaled=image::load_from_memory(&jpeg).unwrap().to_rgb8();assert_eq!(scaled.dimensions(),(31,17));assert!(scaled.get_pixel(15,8)[0]>220 && scaled.get_pixel(15,8)[2]<30);
    }
    #[test]#[ignore="FIFO native CPU benchmark; same pixels, no screen capture"]fn native_jpeg_quality_and_throughput(){
        let(w,h)=(1280u16,800u16);let mut rgb=vec![0u8;w as usize*h as usize*3];for y in 0..h as usize{for x in 0..w as usize{let p=&mut rgb[(y*w as usize+x)*3..][..3];let ink=(x%37<2 || y%23<2)as u8;p.copy_from_slice(&[if ink==1{0}else{(x%256)as u8},if ink==1{0}else{(y%256)as u8},if ink==1{0}else{235}]);}}
        let mut bgr=rgb.clone();for p in bgr.chunks_exact_mut(3){p.swap(0,2)}let native=Encoder::new().unwrap();let mut old=vec![];let mut new=vec![];let(mut old_size,mut new_size)=(0,0);
        for _ in 0..7{let at=std::time::Instant::now();let mut bytes=vec![];image::codecs::jpeg::JpegEncoder::new_with_quality(&mut bytes,65).encode(&rgb,w as u32,h as u32,image::ExtendedColorType::Rgb8).unwrap();old.push(at.elapsed().as_micros());old_size=bytes.len();let at=std::time::Instant::now();let bytes=native.encode(&bgr,w,h,88,true).unwrap();new.push(at.elapsed().as_micros());new_size=bytes.len();}
        old.sort();new.sort();eprintln!("JPEG_BENCH old_q65_median_us={} native_q88_444_median_us={} old_bytes={} new_bytes={} pixels={}x{}",old[3],new[3],old_size,new_size,w,h);assert!(new[3]<old[3],"native encoder must improve the same-pixel CPU cost");assert!(new_size>60_000 && new_size<=768_000);
    }
}
