//! Bounded, orientation-correct display copy. Never rewrites the received original.
use base64::Engine;
use image::ImageDecoder;
use serde::Serialize;
use std::{io::Read, path::Path};

#[derive(Serialize)]
pub struct Preview { pub mime: &'static str, pub data: String, pub width: u32, pub height: u32 }

pub fn read(path: &Path) -> Result<Preview, String> {
    read_sized(path,1280)
}

pub fn thumbnail(path: &Path) -> Result<Preview, String> {
    read_sized(path,160)
}

fn read_sized(path: &Path, edge:u32) -> Result<Preview, String> {
    let file=std::fs::File::open(path).map_err(|_|"照片无法读取，请打开原图重试")?;
    let metadata=file.metadata().map_err(|_|"照片无法读取")?;
    if !metadata.is_file() || metadata.len()>32*1024*1024 {return Err("照片不可读取或过大，请打开原图查看".into())}
    let mut bytes=Vec::new();
    file.take(32*1024*1024+1).read_to_end(&mut bytes).map_err(|_|"照片无法读取")?;
    if bytes.len()>32*1024*1024 {return Err("照片过大，请打开原图查看".into())}
    let mut reader=image::ImageReader::new(std::io::Cursor::new(bytes)).with_guessed_format().map_err(|_|"照片格式错误")?;
    let mut limits=image::Limits::default();
    limits.max_image_width=Some(8192);limits.max_image_height=Some(8192);limits.max_alloc=Some(128*1024*1024);reader.limits(limits);
    let mut decoder=reader.into_decoder().map_err(|_|"照片格式错误")?;
    let (w,h)=decoder.dimensions();
    if u64::from(w)*u64::from(h)>25_000_000 {return Err("照片分辨率过大，请打开原图查看".into())}
    let orientation=decoder.orientation().map_err(|_|"照片方向无法读取")?;
    let mut image=image::DynamicImage::from_decoder(decoder).map_err(|_|"照片无法解码")?;
    image.apply_orientation(orientation);
    let image=if image.width()>edge || image.height()>edge {image.thumbnail(edge,edge)}else{image};
    let image=image.to_rgb8();
    for quality in [80,60,40,20] {
        let mut jpeg=Vec::new();
        image::codecs::jpeg::JpegEncoder::new_with_quality(&mut jpeg,quality).encode_image(&image).map_err(|_|"照片显示失败")?;
        if jpeg.len()<=512*1024 {
            return Ok(Preview{mime:"image/jpeg",data:base64::engine::general_purpose::STANDARD.encode(jpeg),width:image.width(),height:image.height()})
        }
    }
    Err("照片无法预览，请打开原图查看".into())
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn display_copy_is_bounded_and_original_is_unchanged() {
        let dir=std::env::temp_dir().join(format!("linkos-photo-preview-{}",crate::peripheral_protocol::random_id()));
        std::fs::create_dir_all(&dir).unwrap();let path=dir.join("photo.jpg");
        image::RgbImage::from_pixel(2400,1600,image::Rgb([60,120,200])).save(&path).unwrap();
        let original=std::fs::read(&path).unwrap();let p=read(&path).unwrap();
        assert_eq!((p.width,p.height),(1280,853));
        let bytes=base64::engine::general_purpose::STANDARD.decode(p.data).unwrap();assert!(bytes.len()<=512*1024);
        assert_eq!((image::load_from_memory(&bytes).unwrap().width(),image::load_from_memory(&bytes).unwrap().height()),(1280,853));
        assert_eq!(original,std::fs::read(&path).unwrap());
        std::fs::write(&path,b"broken").unwrap();assert!(read(&path).is_err());
        std::fs::remove_dir_all(dir).unwrap();
    }
    #[test]
    fn exif_orientation_is_applied_without_upscaling_small_photos() {
        let dir=std::env::temp_dir().join(format!("linkos-photo-exif-{}",crate::peripheral_protocol::random_id()));
        std::fs::create_dir_all(&dir).unwrap();let path=dir.join("portrait.jpg");
        image::RgbImage::from_pixel(30,20,image::Rgb([210,50,30])).save(&path).unwrap();
        let original=std::fs::read(&path).unwrap();
        let exif=b"Exif\0\0II\x2a\0\x08\0\0\0\x01\0\x12\x01\x03\0\x01\0\0\0\x06\0\0\0\0\0\0\0";
        let mut jpeg=vec![0xff,0xd8,0xff,0xe1];jpeg.extend_from_slice(&((exif.len()+2)as u16).to_be_bytes());jpeg.extend_from_slice(exif);jpeg.extend_from_slice(&original[2..]);
        std::fs::write(&path,&jpeg).unwrap();let p=read(&path).unwrap();assert_eq!((p.width,p.height),(20,30));
        assert_eq!(jpeg,std::fs::read(&path).unwrap());
        std::fs::remove_dir_all(dir).unwrap();
    }
}
