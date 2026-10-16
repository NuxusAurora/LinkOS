//! Windows presentation adapter. Buttons stay in LinkOS so no bearer/action data
//! is persisted in Windows activation arguments. Test instances never show toasts.
use std::collections::BTreeMap;
use windows::{core::{HSTRING,Interface},Data::Xml::Dom::XmlDocument,UI::Notifications::{ToastNotification,ToastNotificationManager,ToastNotifier}};
const APP:&str="dev.linkos.desktop";
pub struct Presenter {notifier:ToastNotifier,shown:BTreeMap<String,(String,ToastNotification)>}
fn escape(s:&str)->String{s.replace('&',"&amp;").replace('<',"&lt;").replace('>',"&gt;").replace('"',"&quot;").replace('\'',"&apos;")}
impl Presenter {
    pub fn new()->Result<Self,String>{
        let (key,_)=winreg::RegKey::predef(winreg::enums::HKEY_CURRENT_USER).create_subkey(format!("Software\\Classes\\AppUserModelId\\{APP}")).map_err(|_|"系统通知注册失败")?;
        key.set_value("DisplayName",&"LinkOS").map_err(|_|"系统通知注册失败")?;
        let notifier=ToastNotificationManager::CreateToastNotifierWithId(&HSTRING::from(APP)).map_err(|_|"系统通知不可用")?;
        Ok(Self{notifier,shown:BTreeMap::new()})
    }
    pub fn sync(&mut self,items:&[crate::notifications::Item])->Result<(),String>{
        let gone=self.shown.keys().filter(|id|!items.iter().any(|i|&i.id==*id)).cloned().collect::<Vec<_>>();
        for id in gone{if let Some((_,toast))=self.shown.remove(&id){let _=self.notifier.Hide(&toast);}}
        for item in items {
            if self.shown.get(&item.id).is_some_and(|(rev,_)|rev==&item.revision){continue}
            let old=self.shown.remove(&item.id);let update=old.is_some();if let Some((_,toast))=old{let _=self.notifier.Hide(&toast);}
            let xml=XmlDocument::new().map_err(|_|"通知显示失败")?;
            xml.LoadXml(&HSTRING::from(format!("<toast duration=\"short\"><visual><binding template=\"ToastGeneric\"><text>{}</text><text>{}</text><text>{}</text></binding></visual><audio silent=\"true\"/></toast>",escape(&item.app),escape(&item.title),escape(&item.text)))).map_err(|_|"通知显示失败")?;
            let toast=ToastNotification::CreateToastNotification(&xml).map_err(|_|"通知显示失败")?;
            // Never retain phone content in Action Center after the transient banner.
            toast.SetExpiresOnReboot(true).map_err(|_|"通知显示失败")?;
            toast.SetSuppressPopup(update).map_err(|_|"通知显示失败")?;
            let ticks=std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).unwrap_or_default().as_secs()+15;
            let boxed=windows::Foundation::PropertyValue::CreateDateTime(windows::Foundation::DateTime{UniversalTime:((ticks+11644473600)*10_000_000) as i64}).map_err(|_|"通知显示失败")?;
            let expiration:windows::Foundation::IReference<windows::Foundation::DateTime>=boxed.cast().map_err(|_|"通知显示失败")?;
            toast.SetExpirationTime(&expiration).map_err(|_|"通知显示失败")?;
            self.notifier.Show(&toast).map_err(|_|"系统横幅未能显示，请在 LinkOS 查看通知")?;
            self.shown.insert(item.id.clone(),(item.revision.clone(),toast));
        }Ok(())
    }
}
impl Drop for Presenter {fn drop(&mut self){for(_,(_,toast))in std::mem::take(&mut self.shown){let _=self.notifier.Hide(&toast);}}}
#[cfg(test)]mod tests{#[test]fn xml_escaping(){assert_eq!(super::escape("<&\"'>"),"&lt;&amp;&quot;&apos;&gt;");}}
