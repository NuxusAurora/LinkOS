//! Viewer geometry only; dimensions come from the authenticated hub snapshot.
use tauri::{LogicalSize, Manager, PhysicalPosition};

#[derive(Default)]
pub struct Viewer {
    pub id: String,
    dimensions: (u32, u32),
}

/// Largest complete frame within the available client area, without upscaling past 960px.
fn fitted(width: u32, height: u32, available: (f64, f64)) -> Option<LogicalSize<f64>> {
    if width == 0 || height == 0 || !available.0.is_finite() || !available.1.is_finite()
        || available.0 <= 0.0 || available.1 <= 0.0 { return None; }
    let scale = (available.0 / width as f64)
        .min(available.1 / height as f64)
        .min(960.0 / width.max(height) as f64);
    // Bound floating point roundoff before passing dimensions to the window manager.
    Some(LogicalSize::new((width as f64 * scale).min(available.0), (height as f64 * scale).min(available.1)))
}

impl Viewer {
    pub fn fit(&mut self, app: &tauri::AppHandle, label: &str, width: u32, height: u32) {
        if width == 0 || height == 0 || self.dimensions == (width, height) { return; }
        let Some(window) = app.get_webview_window(label) else { return; };
        // Leave explicit fullscreen/maximize choices alone. Retry after returning to a window.
        if window.is_fullscreen().unwrap_or(true) || window.is_maximized().unwrap_or(true) { return; }
        let Ok(Some(monitor)) = window.current_monitor() else { return; };
        let (Ok(inner), Ok(outer), Ok(position)) = (window.inner_size(), window.outer_size(), window.outer_position()) else { return; };
        let factor = monitor.scale_factor();
        let work = monitor.work_area();
        let border_w = outer.width.saturating_sub(inner.width) as f64;
        let border_h = outer.height.saturating_sub(inner.height) as f64;
        let margin = 16.0 * factor;
        let Some(size) = fitted(width, height, (
            (work.size.width as f64 - border_w - margin * 2.0) / factor,
            (work.size.height as f64 - border_h - margin * 2.0) / factor,
        )) else { return; };
        let new_w = (size.width * factor + border_w).ceil() as i32;
        let new_h = (size.height * factor + border_h).ceil() as i32;
        let left = work.position.x + margin as i32;
        let top = work.position.y + margin as i32;
        let right = (work.position.x + work.size.width as i32 - margin as i32 - new_w).max(left);
        let bottom = (work.position.y + work.size.height as i32 - margin as i32 - new_h).max(top);
        let x = (position.x + (outer.width as i32 - new_w) / 2).clamp(left, right);
        let y = (position.y + (outer.height as i32 - new_h) / 2).clamp(top, bottom);
        if window.set_size(size).is_ok() {
            let _ = window.set_position(PhysicalPosition::new(x, y));
            self.dimensions = (width, height);
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn complete_frame_fills_portrait_landscape_and_scaled_work_areas() {
        for (w, h) in [(1080, 2340), (2340, 1080), (1080, 1920), (1920, 1080)] {
            for available in [(1880.0, 980.0), (1240.0, 640.0), (820.0, 500.0)] {
                let size = fitted(w, h, available).unwrap();
                assert!(size.width <= available.0 && size.height <= available.1);
                assert!((size.width / size.height - w as f64 / h as f64).abs() < 1e-9);
                // Integer rounding by the window manager still leaves at least 99% frame area.
                let ratio = w as f64 / h as f64;
                let client_ratio = size.width.round() / size.height.round();
                assert!((ratio / client_ratio).min(client_ratio / ratio) > 0.99);
            }
        }
    }
    #[test]
    fn incomplete_or_invalid_geometry_does_not_resize() {
        for (w, h, area) in [(0, 100, (800.0, 600.0)), (100, 0, (800.0, 600.0)), (100, 200, (0.0, 600.0)), (100, 200, (f64::NAN, 600.0))] {
            assert!(fitted(w, h, area).is_none());
        }
    }
}
