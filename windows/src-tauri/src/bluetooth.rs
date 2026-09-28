use serde::Serialize;
use std::sync::{Arc, Mutex};
use windows::{
    Devices::{Bluetooth::{Advertisement::{BluetoothLEAdvertisement, BluetoothLEAdvertisementPublisher, BluetoothLEAdvertisementPublisherStatus, BluetoothLEManufacturerData}, BluetoothAdapter}, Radios::RadioState},
    Foundation::TypedEventHandler,
    Storage::Streams::DataWriter,
};
use crate::protocol;

#[derive(Clone, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct Snapshot {
    pub phase: String,
    pub detail: String,
    pub name: String,
    pub windows_version: u8,
    pub discovery_id: String,
}

struct ActivePublisher {
    publisher: BluetoothLEAdvertisementPublisher,
    token: i64,
}

impl Drop for ActivePublisher {
    fn drop(&mut self) {
        let _ = self.publisher.RemoveStatusChanged(self.token);
        let _ = self.publisher.Stop();
    }
}

pub struct Advertiser {
    active: Option<ActivePublisher>,
    status: Arc<Mutex<(String, String)>>,
    id: [u8; 8],
    name: String,
    os: u8,
}

fn os_version() -> u8 {
    use winreg::{enums::HKEY_LOCAL_MACHINE, RegKey};
    let build = RegKey::predef(HKEY_LOCAL_MACHINE).open_subkey("SOFTWARE\\Microsoft\\Windows NT\\CurrentVersion")
        .and_then(|k| k.get_value::<String, _>("CurrentBuildNumber")).ok().and_then(|v| v.parse::<u32>().ok());
    match build { Some(n) if n >= 22000 => 11, Some(n) if n >= 10240 => 10, _ => 0 }
}

impl Advertiser {
    pub fn new() -> Result<Self, String> {
        let mut id = [0; 8];
        getrandom::fill(&mut id).map_err(|e| e.to_string())?;
        Ok(Self { active: None, status: Arc::new(Mutex::new(("idle".into(), "开启广播后，Android 手机可发现这台电脑".into()))), id, name: "My PC".into(), os: os_version() })
    }
    pub fn snapshot(&self) -> Snapshot {
        let (phase, detail) = self.status.lock().unwrap_or_else(|e| e.into_inner()).clone();
        Snapshot { phase, detail, name: self.name.clone(), windows_version: self.os, discovery_id: self.id.map(|b| format!("{b:02x}")).join("") }
    }
    fn set_status(&self, phase: &str, detail: &str) {
        *self.status.lock().unwrap_or_else(|e| e.into_inner()) = (phase.into(), detail.into());
    }
    pub fn start(&mut self, name: String) -> Result<Snapshot, String> {
        // Validate before stopping an existing advertisement.
        let payload = protocol::encode(self.os, self.id, &name)?;
        self.active.take();
        // A new status cell isolates late callbacks from a disposed publisher.
        self.status = Arc::new(Mutex::new(("starting".into(), "正在检查蓝牙并请求广播…".into())));
        self.name = name;
        match self.create_publisher(&payload) {
            Ok(active) => { self.active = Some(active); Ok(self.snapshot()) }
            Err(error) => { self.set_status("error", &error); Err(error) }
        }
    }
    fn create_publisher(&self, payload: &[u8]) -> Result<ActivePublisher, String> {
        let run = || -> windows::core::Result<ActivePublisher> {
            let adapter = BluetoothAdapter::GetDefaultAsync()?.join()?;
            if !adapter.IsLowEnergySupported()? {
                return Err(windows::core::Error::new(windows::core::HRESULT(0x80004005u32 as i32), "此蓝牙适配器不支持 BLE"));
            }
            if adapter.GetRadioAsync()?.join()?.State()? != RadioState::On {
                return Err(windows::core::Error::new(windows::core::HRESULT(0x80004005u32 as i32), "蓝牙未开启。请在 Windows 设置中打开蓝牙后重试"));
            }
            let peripheral = adapter.IsPeripheralRoleSupported()?;
            let advertisement = BluetoothLEAdvertisement::new()?;
            let data = BluetoothLEManufacturerData::new()?;
            data.SetCompanyId(protocol::COMPANY_ID)?;
            let writer = DataWriter::new()?;
            writer.WriteBytes(payload)?;
            data.SetData(&writer.DetachBuffer()?)?;
            advertisement.ManufacturerData()?.Append(&data)?;
            let publisher = BluetoothLEAdvertisementPublisher::Create(&advertisement)?;
            let status = self.status.clone();
            let token = publisher.StatusChanged(&TypedEventHandler::new(move |_: windows::core::Ref<BluetoothLEAdvertisementPublisher>, args: windows::core::Ref<windows::Devices::Bluetooth::Advertisement::BluetoothLEAdvertisementPublisherStatusChangedEventArgs>| {
                if let Some(args) = args.as_ref() {
                    let next = match args.Status()? {
                        BluetoothLEAdvertisementPublisherStatus::Started => ("advertising", "正在广播 · 手机可扫描发现".to_owned()),
                        BluetoothLEAdvertisementPublisherStatus::Waiting => ("waiting", "系统正在等待可用的广播资源".to_owned()),
                        BluetoothLEAdvertisementPublisherStatus::Stopping => ("stopping", "正在停止广播".to_owned()),
                        BluetoothLEAdvertisementPublisherStatus::Stopped => ("stopped", "广播已停止".to_owned()),
                        BluetoothLEAdvertisementPublisherStatus::Aborted => ("error", format!("广播中断：{:?}。请检查蓝牙开关、驱动和广播能力", args.Error()?)),
                        _ => ("starting", "等待系统广播状态".to_owned()),
                    };
                    *status.lock().unwrap_or_else(|e| e.into_inner()) = (next.0.into(), next.1);
                }
                Ok(())
            }))?;
            let active = ActivePublisher { publisher, token };
            if !peripheral { self.set_status("starting", "适配器未声明 Peripheral Role；正在尝试非连接广播，以实际状态为准"); }
            active.publisher.Start()?;
            Ok(active)
        };
        run().map_err(|e| format!("无法广播：{e}。若没有蓝牙适配器，请连接支持 BLE 广播的适配器"))
    }
    pub fn stop(&mut self) -> Snapshot {
        self.active.take();
        self.status = Arc::new(Mutex::new(("stopped".into(), "广播已停止，附近设备不会再收到新的发现报文".into())));
        self.snapshot()
    }
}
