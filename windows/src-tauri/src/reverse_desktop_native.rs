//! Current interactive desktop only. No shell, arbitrary handles, drivers or global DPI changes.
use crate::reverse_desktop::{Action, Backend, Capture, Mode, Window, Profile};
pub fn create()->Result<Box<dyn Backend>,String>{
    #[cfg(windows)]{Ok(Box::new(native::Desktop::new()?))}
    #[cfg(not(windows))]{Err("此电脑不支持反向控制".into())}
}
#[cfg(windows)]mod native {
    use super::*;
    use std::{collections::BTreeMap,ffi::c_void,mem::{size_of,zeroed},ptr::null_mut};
    type Handle=*mut c_void;
    #[repr(C)]#[derive(Clone,Copy,Default,PartialEq)]struct Rect{left:i32,top:i32,right:i32,bottom:i32}
    #[repr(C)]#[derive(Clone,Copy,Default)]struct Point{x:i32,y:i32}
    #[repr(C)]#[derive(Clone,Copy,Default)]struct Placement{length:u32,flags:u32,show:u32,min:Point,max:Point,normal:Rect}
    #[repr(C)]#[derive(Clone,Copy)]struct Mouse{dx:i32,dy:i32,data:u32,flags:u32,time:u32,extra:usize}
    #[repr(C)]#[derive(Clone,Copy)]struct Key{vk:u16,scan:u16,flags:u32,time:u32,extra:usize}
    #[repr(C)]#[derive(Clone,Copy)]union Data{mouse:Mouse,key:Key}
    #[repr(C)]#[derive(Clone,Copy)]struct Input{kind:u32,data:Data}
    #[repr(C)]struct BitmapHeader{size:u32,width:i32,height:i32,planes:u16,bits:u16,compression:u32,image:u32,x:i32,y:i32,used:u32,important:u32}
    #[repr(C)]struct BitmapInfo{header:BitmapHeader,colors:[u32;1]}
    #[link(name="user32")]unsafe extern "system" {
        fn EnumWindows(callback:unsafe extern "system" fn(Handle,isize)->i32,param:isize)->i32;
        fn GetWindowTextW(window:Handle,text:*mut u16,max:i32)->i32;
        fn GetWindowThreadProcessId(window:Handle,pid:*mut u32)->u32;
        fn IsWindow(window:Handle)->i32;fn IsWindowVisible(window:Handle)->i32;
        fn GetWindowLongPtrW(window:Handle,index:i32)->isize;
        fn GetWindowRect(window:Handle,rect:*mut Rect)->i32;
        fn GetWindowPlacement(window:Handle,placement:*mut Placement)->i32;
        fn SetWindowPlacement(window:Handle,placement:*const Placement)->i32;
        fn SetWindowPos(window:Handle,after:Handle,x:i32,y:i32,width:i32,height:i32,flags:u32)->i32;
        fn ShowWindowAsync(window:Handle,command:i32)->i32;
        fn SetForegroundWindow(window:Handle)->i32;fn GetForegroundWindow()->Handle;
        fn WindowFromPoint(point:Point)->Handle;
        fn GetAncestor(window:Handle,flags:u32)->Handle;
        fn SendMessageTimeoutW(window:Handle,message:u32,wparam:usize,lparam:isize,flags:u32,timeout:u32,result:*mut usize)->isize;
        fn SetPropW(window:Handle,name:*const u16,value:Handle)->i32;
        fn GetPropW(window:Handle,name:*const u16)->Handle;
        fn RemovePropW(window:Handle,name:*const u16)->Handle;
        fn SystemParametersInfoW(action:u32,param:u32,value:*mut c_void,flags:u32)->i32;
        fn GetDC(window:Handle)->Handle;fn ReleaseDC(window:Handle,dc:Handle)->i32;
        fn GetSystemMetrics(index:i32)->i32;
        fn SetCursorPos(x:i32,y:i32)->i32;
        fn GetAsyncKeyState(key:i32)->i16;
        fn SendInput(count:u32,input:*const Input,size:i32)->u32;
        fn OpenInputDesktop(flags:u32,inherit:i32,access:u32)->Handle;
        fn GetUserObjectInformationW(object:Handle,index:i32,value:*mut c_void,length:u32,needed:*mut u32)->i32;
        fn CloseDesktop(desktop:Handle)->i32;
        fn SetThreadDpiAwarenessContext(context:Handle)->Handle;
    }
    #[link(name="shell32")]unsafe extern "system" {
        fn ShellExecuteW(parent:Handle,operation:*const u16,file:*const u16,parameters:*const u16,directory:*const u16,show:i32)->Handle;
    }
    #[link(name="gdi32")]unsafe extern "system" {
        fn CreateCompatibleDC(dc:Handle)->Handle;fn DeleteDC(dc:Handle)->i32;
        fn CreateDIBSection(dc:Handle,info:*const BitmapInfo,usage:u32,bits:*mut *mut c_void,section:Handle,offset:u32)->Handle;
        fn SelectObject(dc:Handle,object:Handle)->Handle;fn DeleteObject(object:Handle)->i32;
        fn StretchBlt(target:Handle,x:i32,y:i32,w:i32,h:i32,source:Handle,sx:i32,sy:i32,sw:i32,sh:i32,operation:u32)->i32;
        fn BitBlt(target:Handle,x:i32,y:i32,w:i32,h:i32,source:Handle,sx:i32,sy:i32,operation:u32)->i32;
        fn SetStretchBltMode(dc:Handle,mode:i32)->i32;
        fn GdiFlush()->i32;
    }
    fn interactive()->Result<(),String>{unsafe{
        let desktop=OpenInputDesktop(0,0,1);if desktop.is_null(){return Err("电脑已锁定或正在系统确认".into())}
        let mut name=[0u16;64];let mut needed=0;
        let ok=GetUserObjectInformationW(desktop,2,name.as_mut_ptr().cast(),128,&mut needed)!=0;CloseDesktop(desktop);
        let end=name.iter().position(|c|*c==0).unwrap_or(64);
        if !ok || String::from_utf16_lossy(&name[..end])!="Default"{return Err("请在电脑完成解锁或系统确认后重新开始".into())}Ok(())
    }}
    fn activate(window:Handle)->Result<(),String>{unsafe{
        #[cfg(test)]eprintln!("reverse native: activate begin");
        interactive()?;
        if GetForegroundWindow()==window || SetForegroundWindow(window)!=0{return Ok(())}
        #[cfg(test)]eprintln!("reverse native: direct denied, caption fallback");
        if [1,2,0x10,0x11,0x12,0x5b,0x5c].iter().any(|key|GetAsyncKeyState(*key)<0){return Err("电脑正在输入，请松开按键后重试".into())}
        // A remote sidebar selection is an explicit user activation. Raise without stealing
        // focus, then click only a verified, visible non-client caption. Never click client
        // content, a system menu, minimize/maximize/close, or change foreground lock policy.
        if SetWindowPos(window,null_mut(),0,0,0,0,0x4000|1|2|0x10|0x40)==0{return Err("应用窗口无法显示".into())}
        #[cfg(test)]eprintln!("reverse native: raise queued");
        for _ in 0..10 {
            let mut r=Rect::default();if GetWindowRect(window,&mut r)==0{break}
            let x=r.left+(r.right-r.left)/2;
            for offset in [12,20,28,36] {
                let point=Point{x,y:r.top+offset};if point.x<0 || point.y<0 || point.x>32767 || point.y>32767 {continue}
                if GetAncestor(WindowFromPoint(point),2)!=window{continue}
                let packed=(((point.y as u16 as u32)<<16)|(point.x as u16 as u32))as isize;let mut hit=0usize;
                if SendMessageTimeoutW(window,0x84,0,packed,0x23,100,&mut hit)==0{return Err("应用窗口没有响应".into())}
                #[cfg(test)]eprintln!("reverse native: hit={hit}");
                if hit!=2{continue}
                if SetCursorPos(point.x,point.y)==0 || GetAncestor(WindowFromPoint(point),2)!=window {return Err("电脑窗口位置已变化，请重试".into())}
                let pair=[mouse(2,0),mouse(4,0)];let count=SendInput(2,pair.as_ptr(),size_of::<Input>()as i32);
                #[cfg(test)]eprintln!("reverse native: activation click count={count}");
                if count!=2 {let up=mouse(4,0);SendInput(1,&up,size_of::<Input>()as i32);return Err("电脑未允许激活窗口".into())}
                for _ in 0..20{if GetForegroundWindow()==window{#[cfg(test)]eprintln!("reverse native: activation complete");return Ok(())}std::thread::sleep(std::time::Duration::from_millis(10));}
                return Err("电脑未允许切换应用，请使用传统模式".into())
            }
            std::thread::sleep(std::time::Duration::from_millis(20));
        }
        Err("应用没有可安全点击的标题栏，请使用传统模式".into())
    }}
    struct Entry{handle:isize,pid:u32,thread:u32,marker:usize,title:String,original:Option<Placement>}
    pub struct Desktop{entries:BTreeMap<String,Entry>,selected:String,mode:Mode,rect:Rect,view:u32,property:Vec<u16>,dpi:isize,next_marker:usize,gpu:Option<crate::reverse_desktop_capture::Capture>,jpeg:crate::reverse_desktop_jpeg::Encoder}
    impl Desktop {
        pub fn new()->Result<Self,String>{interactive()?;let jpeg=crate::reverse_desktop_jpeg::Encoder::new()?;Ok(Self{entries:BTreeMap::new(),selected:String::new(),mode:Mode::Phone,rect:Rect::default(),view:0,property:format!("LinkOS.Reverse.{}",crate::session_protocol::random()?).encode_utf16().chain(Some(0)).collect(),dpi:unsafe{SetThreadDpiAwarenessContext(-4isize as Handle)} as isize,next_marker:1,gpu:crate::reverse_desktop_capture::Capture::new().ok(),jpeg})}
        fn valid(&self,e:&Entry)->bool{unsafe{let mut pid=0;IsWindow(e.handle as Handle)!=0 && GetWindowThreadProcessId(e.handle as Handle,&mut pid)==e.thread && pid==e.pid && GetPropW(e.handle as Handle,self.property.as_ptr()) as usize==e.marker}}
        fn restore(&mut self){let keys=self.entries.keys().cloned().collect::<Vec<_>>();for key in keys {let valid=self.valid(&self.entries[&key]);let e=self.entries.get_mut(&key).unwrap();if let Some(p)=e.original.take(){if valid{unsafe{let mut p=p;p.flags|=4;SetWindowPlacement(e.handle as Handle,&p);}}}}}
        fn bounds(&self)->Result<Rect,String>{unsafe{
            if self.mode==Mode::Traditional {let r=Rect{left:0,top:0,right:GetSystemMetrics(0),bottom:GetSystemMetrics(1)};return Ok(r)}
            let e=self.entries.get(&self.selected).filter(|e|self.valid(e)).ok_or("所选应用已关闭，请重新开始")?;
            let mut r=Rect::default();if GetWindowRect(e.handle as Handle,&mut r)==0 || r.right-r.left<64 || r.bottom-r.top<64{return Err("所选应用窗口不可见".into())}
            // Screen capture includes only the visible part on the primary monitor.
            r.left=r.left.max(0);r.top=r.top.max(0);r.right=r.right.min(GetSystemMetrics(0));r.bottom=r.bottom.min(GetSystemMetrics(1));
            if r.right-r.left<64 || r.bottom-r.top<64{return Err("请将所选应用移到主屏幕".into())}Ok(r)
        }}
    }
    unsafe extern "system" fn enumerate(window:Handle,param:isize)->i32{unsafe{
        let rows=&mut *(param as *mut Vec<(isize,u32,u32,String)>);if rows.len()>=12{return 0}
        if IsWindowVisible(window)==0 || GetWindowLongPtrW(window,-20)&0x80!=0{return 1}
        let mut text=[0u16;61];let count=GetWindowTextW(window,text.as_mut_ptr(),61);if count==0{return 1}
        let title=String::from_utf16_lossy(&text[..count as usize]).chars().filter(|c|!c.is_control()).take(32).collect::<String>();
        if title.is_empty() || title=="Program Manager" {return 1}
        let mut pid=0;let thread=GetWindowThreadProcessId(window,&mut pid);rows.push((window as isize,pid,thread,title));1
    }}
    impl Backend for Desktop {
        fn windows(&mut self)->Result<Vec<Window>,String>{
            interactive()?;let mut rows:Vec<(isize,u32,u32,String)>=vec![];unsafe{EnumWindows(enumerate,&mut rows as *mut _ as isize);}
            // Never reassign a retired token, even if Windows reuses a native handle.
            let retired=self.entries.iter().filter(|(_,e)|!self.valid(e)).map(|(k,_)|k.clone()).collect::<Vec<_>>();for key in retired{self.entries.remove(&key);}
            let mut result=vec![];
            for (handle,pid,thread,title) in rows {
                let token=if let Some((key,e))=self.entries.iter_mut().find(|(_,e)|e.handle==handle){e.title=title.clone();key.clone()}else{
                    if self.entries.len()>=64{continue}
                    let token=crate::reverse_desktop::random_id()?;let marker=self.next_marker;self.next_marker+=1;
                    if unsafe{SetPropW(handle as Handle,self.property.as_ptr(),marker as Handle)}==0{continue}
                    self.entries.insert(token.clone(),Entry{handle,pid,thread,marker,title:title.clone(),original:None});token
                };result.push(Window{token,title});
            }Ok(result)
        }
        fn configure(&mut self,mode:Mode,selected:Option<&str>)->Result<(),String>{
            interactive()?;self.restore();
            if let Some(token)=selected {if !self.entries.get(token).is_some_and(|e|self.valid(e)){return Err("应用窗口已失效，请重新开始".into())}self.selected=token.into();}
            self.mode=mode;
            if mode==Mode::Phone {
                let e=self.entries.get(&self.selected).filter(|e|self.valid(e)).ok_or("请先在电脑打开一个应用")?;let h=e.handle as Handle;
                let mut p=Placement{length:size_of::<Placement>() as u32,..Default::default()};let mut area=Rect::default();
                unsafe{
                    if GetWindowPlacement(h,&mut p)==0 || SystemParametersInfoW(0x30,0,(&mut area as *mut Rect).cast(),0)==0{return Err("无法读取电脑窗口布局".into())}
                    self.entries.get_mut(&self.selected).unwrap().original=Some(p);
                    ShowWindowAsync(h,9);
                    let height=(area.bottom-area.top).min(1200).max(200);let width=(height*3/5).max(320);
                    if SetWindowPos(h,null_mut(),area.left,area.top,width,height,0x4000|0x0010)==0{return Err("应用不允许调整窗口".into())}
                    let mut portrait=false;
                    for _ in 0..20{let mut actual=Rect::default();if GetWindowRect(h,&mut actual)!=0 && actual.bottom-actual.top>actual.right-actual.left && (actual.left-area.left).abs()<=4 && (actual.top-area.top).abs()<=4{portrait=true;break}std::thread::sleep(std::time::Duration::from_millis(25));}
                    if !portrait{return Err("应用不支持竖屏窗口，请使用传统模式".into())}
                    activate(h)?;
                }
            }else if selected.is_some(){let h=self.entries[&self.selected].handle as Handle;unsafe{ShowWindowAsync(h,9);}activate(h)?;}
            self.rect=Rect::default();self.view=self.view.checked_add(1).ok_or("画面标识已用尽")?;Ok(())
        }
        fn selected(&self)->String{self.selected.clone()}
        fn capture(&mut self,profile:Profile)->Result<Capture,String>{
            interactive()?;let r=self.bounds()?;if r!=self.rect{self.rect=r;if let Some(gpu)=&mut self.gpu{gpu.invalidate()}self.view=self.view.checked_add(1).ok_or("画面标识已用尽")?}
            let(sw,sh)=((r.right-r.left)as u32,(r.bottom-r.top)as u32);
            #[cfg(test)]let pixels_at=std::time::Instant::now();
            let captured=if let Some(gpu)=&mut self.gpu{match gpu.pixels(r.left,r.top,sw,sh){Ok(pixels)=>pixels,Err(_)=>{self.gpu=None;None}}}else{None};
            #[cfg(test)]eprintln!("reverse native: GPU {}",captured.is_some());
            let pixels=if captured.is_some(){captured}else if sw<=8192 && sh<=8192 && sw as u64*sh as u64<=16_000_000{Some(capture_bgra(r,sw as u16,sh as u16)?)}else{None};
            #[cfg(test)]eprintln!("reverse native: direct GDI/pixels {}ms",pixels_at.elapsed().as_millis());
            let mut max=profile.max_edge()as u32;
            loop {
                let scale=(max as f64/(r.right-r.left).max(r.bottom-r.top) as f64).min(1.0);
                let w=((r.right-r.left)as f64*scale).round().max(1.0)as u16;let h=((r.bottom-r.top)as f64*scale).round().max(1.0)as u16;
                #[cfg(test)]eprintln!("reverse native: capture {:?} {}x{} -> {}x{}",self.mode,r.right-r.left,r.bottom-r.top,w,h);
                let fallback;let(bgra,pw,ph)=if let Some(p)=&pixels{(p.as_slice(),sw,sh)}else{fallback=capture_bgra(r,w,h)?;(fallback.as_slice(),w as u32,h as u32)};
                let mut jpeg=self.jpeg.encode_bgra_resized(bgra,pw,ph,w,h,if profile==Profile::Hd{88}else{65},profile==Profile::Hd)?;
                if jpeg.len()>profile.max_jpeg() && profile==Profile::Hd{jpeg=self.jpeg.encode_bgra_resized(bgra,pw,ph,w,h,76,true)?;}
                if jpeg.len()<=profile.max_jpeg(){return Ok(Capture{jpeg,width:w,height:h,view:self.view})}
                if max<=320{return Err("电脑画面过于复杂，请缩小窗口后重试".into())}max=max*3/4;
            }
        }
        fn input(&mut self,action:&Action)->Result<(),String>{
            interactive()?;let r=self.bounds()?;if r!=self.rect{return Ok(())}
            if self.mode==Mode::Phone {let e=self.entries.get(&self.selected).ok_or("应用已关闭")?;if unsafe{GetForegroundWindow()}!=e.handle as Handle{return Err("电脑焦点已改变，请重新选择应用".into())}}
            if [0x10,0x11,0x12,0x5b,0x5c].iter().any(|key|unsafe{GetAsyncKeyState(*key)}<0){return Err("电脑正在使用组合键，请松开后重新开始".into())}
            let mut inputs=vec![];
            match action {
                Action::Click{x,y,button,..}=>{
                    let point=Point{x:r.left+(*x as i32*(r.right-r.left-1)/10000),y:r.top+(*y as i32*(r.bottom-r.top-1)/10000)};
                    if self.mode==Mode::Phone && unsafe{GetAncestor(WindowFromPoint(point),2)}!=self.entries[&self.selected].handle as Handle{return Err("应用被其他窗口遮挡，请重新选择应用".into())}
                    if unsafe{SetCursorPos(point.x,point.y)}==0{return Err("电脑指针无法定位".into())}
                    if self.mode==Mode::Phone && unsafe{GetAncestor(WindowFromPoint(point),2)}!=self.entries[&self.selected].handle as Handle{return Err("电脑窗口位置已变化，请重新选择应用".into())}
                    let (down,up)=if button=="right"{(8,16)}else{(2,4)};
                    for _ in 0..if button=="double"{2}else{1}{inputs.push(mouse(down,0));inputs.push(mouse(up,0))}
                },
                Action::Scroll{delta,..}=>{if self.mode==Mode::Phone {let point=Point{x:(r.left+r.right)/2,y:(r.top+r.bottom)/2};if unsafe{GetAncestor(WindowFromPoint(point),2)}!=self.entries[&self.selected].handle as Handle{return Err("应用被其他窗口遮挡，请重新选择应用".into())}if unsafe{SetCursorPos(point.x,point.y)}==0{return Err("电脑指针无法定位".into())}}inputs.push(mouse(0x800,*delta as i32 as u32))},
                Action::Text{text,..}=>for unit in text.encode_utf16(){inputs.push(key(0,unit,4));inputs.push(key(0,unit,6));},
                Action::Key{key:k,..} if k=="apps"=>{
                    let folder:Vec<u16>="shell:AppsFolder".encode_utf16().chain(Some(0)).collect();
                    let result=unsafe{ShellExecuteW(null_mut(),std::ptr::null(),folder.as_ptr(),std::ptr::null(),std::ptr::null(),1)};
                    return if result as isize>32{Ok(())}else{Err("电脑无法打开应用列表".into())};
                },
                Action::Key{key:k,..} if matches!(k.as_str(),"copy"|"paste"|"desktop")=>{
                    let (modifier,letter)=match k.as_str(){"copy"=>(0x11,0x43),"paste"=>(0x11,0x56),_=>(0x5b,0x4d)};
                    if unsafe{GetAsyncKeyState(letter as i32)}<0{return Err("电脑正在输入，请稍后重试".into())}
                    inputs.extend([key(modifier,0,0),key(letter,0,0),key(letter,0,2),key(modifier,0,2)]);
                },
                Action::Key{key:k,..}=>{let vk=match k.as_str(){"enter"=>13,"backspace"=>8,"tab"=>9,"escape"=>27,"left"=>37,"up"=>38,"right"=>39,"down"=>40,"delete"=>46,_=>return Err("按键无效".into())};inputs.push(key(vk,0,0));inputs.push(key(vk,0,2));},
                _=>return Err("电脑操作无效".into())
            }
            if unsafe{SendInput(inputs.len()as u32,inputs.as_ptr(),size_of::<Input>()as i32)}!=inputs.len()as u32 {
                // Partial insertion must not leave a modifier/button held. Only release our own pairs.
                let releases=inputs.iter().copied().filter(|i|unsafe{if i.kind==0{i.data.mouse.flags&(4|16)!=0}else{i.data.key.flags&2!=0}}).collect::<Vec<_>>();
                unsafe{SendInput(releases.len()as u32,releases.as_ptr(),size_of::<Input>()as i32);}
                return Err("电脑未允许输入，请在电脑处理系统确认后重试".into())
            }Ok(())
        }
    }
    fn mouse(flags:u32,data:u32)->Input{Input{kind:0,data:Data{mouse:Mouse{dx:0,dy:0,data,flags,time:0,extra:0}}}}
    fn key(vk:u16,scan:u16,flags:u32)->Input{let mut input:Input=unsafe{zeroed()};input.kind=1;input.data.key=Key{vk,scan,flags,time:0,extra:0};input}
    impl Drop for Desktop{fn drop(&mut self){self.restore();unsafe{for e in self.entries.values(){if self.valid(e){RemovePropW(e.handle as Handle,self.property.as_ptr());}}if self.dpi!=0{SetThreadDpiAwarenessContext(self.dpi as Handle);}}}}
    struct Surface{source:Handle,target:Handle,bitmap:Handle,old:Handle,bits:*mut c_void}
    impl Drop for Surface{fn drop(&mut self){unsafe{if !self.old.is_null(){SelectObject(self.target,self.old);}if !self.bitmap.is_null(){DeleteObject(self.bitmap);}if !self.target.is_null(){DeleteDC(self.target);}if !self.source.is_null(){ReleaseDC(null_mut(),self.source);}}}}
    fn capture_bgra(rect:Rect,w:u16,h:u16)->Result<Vec<u8>,String>{unsafe{
        #[cfg(test)]let at=std::time::Instant::now();
        let mut s=Surface{source:GetDC(null_mut()),target:null_mut(),bitmap:null_mut(),old:null_mut(),bits:null_mut()};if s.source.is_null(){return Err("电脑屏幕不可用".into())}
        s.target=CreateCompatibleDC(s.source);if s.target.is_null(){return Err("电脑画面缓冲不可用".into())}
        let mut info:BitmapInfo=zeroed();info.header=BitmapHeader{size:40,width:w as i32,height:-(h as i32),planes:1,bits:32,compression:0,image:0,x:0,y:0,used:0,important:0};
        s.bitmap=CreateDIBSection(s.source,&info,0,&mut s.bits,null_mut(),0);if s.bitmap.is_null() || s.bits.is_null(){return Err("电脑画面分配失败".into())}
        s.old=SelectObject(s.target,s.bitmap);if s.old.is_null() || s.old as isize == -1 {s.old=null_mut();return Err("电脑画面缓冲绑定失败".into())}SetStretchBltMode(s.target,4);
        #[cfg(test)]eprintln!("GDI_STEP allocated {}ms",at.elapsed().as_millis());
        let copied=if w as i32==rect.right-rect.left && h as i32==rect.bottom-rect.top{BitBlt(s.target,0,0,w as i32,h as i32,s.source,rect.left,rect.top,0x00cc0020|0x40000000)}else{StretchBlt(s.target,0,0,w as i32,h as i32,s.source,rect.left,rect.top,rect.right-rect.left,rect.bottom-rect.top,0x00cc0020|0x40000000)};
        if copied==0{return Err("电脑画面采集失败".into())}
        #[cfg(test)]eprintln!("GDI_STEP copied {}ms",at.elapsed().as_millis());
        //32bpp already matches desktop storage and DWORD alignment. WIC converts color natively.
        GdiFlush();
        #[cfg(test)]eprintln!("GDI_STEP flushed {}ms",at.elapsed().as_millis());
        let result=std::slice::from_raw_parts(s.bits.cast::<u8>(),w as usize*h as usize*4).to_vec();
        #[cfg(test)]eprintln!("GDI_STEP read {}ms",at.elapsed().as_millis());
        drop(s);
        #[cfg(test)]eprintln!("GDI_STEP dropped {}ms",at.elapsed().as_millis());
        Ok(result)
    }}
}
