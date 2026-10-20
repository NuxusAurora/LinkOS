// Pure protocol library; production session routing is intentionally connected in step 3.
pub mod screen_media;
pub mod mirror_protocol;
pub mod mirror_audio_protocol;
#[cfg(windows)]pub mod mirror_drag;
#[cfg(windows)]pub mod runtime_config;
