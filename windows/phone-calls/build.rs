fn main() {
    println!("cargo:rerun-if-env-changed=LINKOS_CALL_PROBE_IDENTITY");
    if std::env::var("LINKOS_CALL_PROBE_IDENTITY").as_deref() == Ok("1") {
        tauri_winres::WindowsResource::new()
            .set_manifest_file("package/probe.manifest")
            .compile().expect("compile probe identity manifest");
    }
}
