use windows::core::PCWSTR;
use windows::Win32::Foundation::{CloseHandle, GetLastError, HANDLE, ERROR_ALREADY_EXISTS};
use windows::Win32::System::Threading::CreateMutexW;

const INSTANCE_NAME: &str = "Local\\LinkOS.Desktop.SingleInstance.v1";

/// The kernel object exists only while a process holds a handle. No stale PID file.
pub struct InstanceGuard(HANDLE);

impl InstanceGuard {
    pub fn acquire() -> windows::core::Result<Option<Self>> {
        Self::named(INSTANCE_NAME)
    }

    pub fn named(name: &str) -> windows::core::Result<Option<Self>> {
        let wide: Vec<u16> = name.encode_utf16().chain(Some(0)).collect();
        unsafe {
            // We use object existence, not mutex ownership, for process exclusion.
            let handle = CreateMutexW(None, false, PCWSTR(wide.as_ptr()))?;
            let existed = GetLastError() == ERROR_ALREADY_EXISTS;
            if existed {
                let _ = CloseHandle(handle);
                Ok(None)
            } else {
                Ok(Some(Self(handle)))
            }
        }
    }
}

impl Drop for InstanceGuard {
    fn drop(&mut self) {
        unsafe { let _ = CloseHandle(self.0); }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::process::Command;

    fn name(suffix: &str) -> String {
        format!("Local\\LinkOS.InstanceTest.{}.{suffix}", std::process::id())
    }

    #[test]
    fn duplicate_is_rejected_until_guard_drops() {
        let name = name("lifetime");
        let guard = InstanceGuard::named(&name).unwrap().unwrap();
        assert!(InstanceGuard::named(&name).unwrap().is_none());
        drop(guard);
        assert!(InstanceGuard::named(&name).unwrap().is_some());
    }

    #[test]
    fn child_probe() {
        let Ok(name) = std::env::var("LINKOS_TEST_INSTANCE_NAME") else { return };
        let acquired = InstanceGuard::named(&name).unwrap();
        assert_eq!(acquired.is_some(), std::env::var("LINKOS_TEST_INSTANCE_EXPECT").unwrap() == "acquired");
    }

    #[test]
    fn excludes_another_process_and_releases_after_exit() {
        let name = name("process");
        let probe = |expected: &str| {
            let output = Command::new(std::env::current_exe().unwrap())
                .args(["--exact", "single_instance::tests::child_probe", "--nocapture"])
                .env("LINKOS_TEST_INSTANCE_NAME", &name)
                .env("LINKOS_TEST_INSTANCE_EXPECT", expected)
                .output().unwrap();
            assert!(output.status.success(), "{}", String::from_utf8_lossy(&output.stdout));
        };
        let guard = InstanceGuard::named(&name).unwrap().unwrap();
        probe("blocked");
        drop(guard);
        probe("acquired");
        // The child exited without leaving a lock behind.
        assert!(InstanceGuard::named(&name).unwrap().is_some());
    }
}
