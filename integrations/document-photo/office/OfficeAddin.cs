using System;
using System.IO;
using System.Runtime.InteropServices;
using System.Threading;
using System.Threading.Tasks;
using System.Windows.Forms;

namespace LinkOS.DocumentPhoto {
    [ComVisible(true), Guid("B65AD801-ABAF-11D0-BB8B-00A0C90F2744"), InterfaceType(ComInterfaceType.InterfaceIsIDispatch)]
    public interface IAddinLifecycle {
        [DispId(1)] void OnConnection([MarshalAs(UnmanagedType.IDispatch)] object application, int mode, [MarshalAs(UnmanagedType.IDispatch)] object addin, ref Array custom);
        [DispId(2)] void OnDisconnection(int mode, ref Array custom);
        [DispId(3)] void OnAddInsUpdate(ref Array custom);
        [DispId(4)] void OnStartupComplete(ref Array custom);
        [DispId(5)] void OnBeginShutdown(ref Array custom);
    }
    [ComVisible(true), Guid("000C0396-0000-0000-C000-000000000046"), InterfaceType(ComInterfaceType.InterfaceIsDual)]
    public interface IRibbonExtensibility { [DispId(1)] string GetCustomUI(string ribbonId); }
    [ComVisible(true), Guid("5A5AE05B-64B8-4C13-B9DB-E1E1AE63B210"), ProgId("LinkOS.DocumentPhoto"), ClassInterface(ClassInterfaceType.AutoDispatch)]
    public sealed class OfficeAddin : IAddinLifecycle, IRibbonExtensibility {
        dynamic application;
        Control dispatcher;
        CancellationTokenSource pending;
        dynamic ribbon;
        readonly Func<IPhotoApi> createApi;
        readonly Action<string> report;
        public OfficeAddin() : this(() => new LocalPhotoApi(LocalPhotoApi.DefaultDirectory), text => MessageBox.Show(text, "LinkOS", MessageBoxButtons.OK, MessageBoxIcon.Information)) { }
        public OfficeAddin(Func<IPhotoApi> createApi, Action<string> report) { this.createApi = createApi; this.report = report; }
        public void OnConnection(object app, int mode, object addin, ref Array custom) { application = app; dispatcher = new Control(); var handle = dispatcher.Handle; }
        public void OnDisconnection(int mode, ref Array custom) { Shutdown(); }
        public void OnAddInsUpdate(ref Array custom) { }
        public void OnStartupComplete(ref Array custom) { }
        public void OnBeginShutdown(ref Array custom) { Shutdown(); }
        void Shutdown() { if (pending != null) pending.Cancel(); if (dispatcher != null) dispatcher.Dispose(); dispatcher = null; application = null; ribbon = null; }
        public string GetCustomUI(string ribbonId) {
            using (var stream = typeof(OfficeAddin).Assembly.GetManifestResourceStream("LinkOS.DocumentPhoto.ribbon.xml")) using (var reader = new StreamReader(stream)) return reader.ReadToEnd();
        }
        public void OnRibbonLoad(object value) { ribbon = value; }
        void Invalidate() { try { if (ribbon != null) ribbon.Invalidate(); } catch { } }
        public string GetLabel(object control) { return pending == null ? "插入手机照片" : "取消插入手机照片"; }
        public bool CanInsert(object control) {
            if (pending != null) return true;
            try { return application != null && application.Documents.Count > 0 && !application.ActiveDocument.ReadOnly && application.ActiveDocument.ProtectionType == -1; } catch { return false; }
        }
        public async void InsertPhoto(object control) {
            if (pending != null) { pending.Cancel(); return; }
            if (!CanInsert(control) || dispatcher == null) return;
            dynamic range = null, document = null, context = null;
            var cancellation = new CancellationTokenSource(); pending = cancellation; Invalidate();
            PhotoSession session = null;
            try {
                // Both objects stay on this host STA; never access them in the polling worker.
                context = ((dynamic)control).Context;
                range = context.Selection.Range.Duplicate; range.Collapse(1); document = range.Document;
                var api = createApi();
                session = new PhotoSession(api, TimeSpan.FromMinutes(4));
                string[] devices = await Task.Run(() => session.Devices());
                cancellation.Token.ThrowIfCancellationRequested();
                string device = PhonePicker.Select(api, devices); if (device == null) throw new OperationCanceledException();
                string photo = await Task.Run(() => {
                    session.Begin(device);
                    try {
                        while (true) {
                            cancellation.Token.ThrowIfCancellationRequested();
                            string path = session.Poll(); if (path != null) return path;
                            if (cancellation.Token.WaitHandle.WaitOne(400)) cancellation.Token.ThrowIfCancellationRequested();
                        }
                    } finally { if (cancellation.IsCancellationRequested) session.Cancel(); }
                });
                cancellation.Token.ThrowIfCancellationRequested();
                if (dispatcher == null || dispatcher.IsDisposed) throw new OperationCanceledException();
                // WindowsFormsSynchronizationContext resumes this continuation on the original STA.
                if (document.Windows.Count == 0 || document.ReadOnly || document.ProtectionType != -1) throw new InvalidOperationException("原文档已关闭或不可编辑");
                PhotoSession.ValidatePhoto(photo);
                range.InlineShapes.AddPicture(photo, false, true, range);
                try { context.Activate(); } catch { /* The photo is already embedded in its original document. */ }
            } catch (OperationCanceledException) { }
            catch (Exception) { if (!cancellation.IsCancellationRequested && dispatcher != null && !dispatcher.IsDisposed) report("无法插入手机照片。请确认LinkOS已连接手机、拍照已完成且原文档可编辑。"); }
            var retired = session; if (retired != null) await Task.Run(() => retired.Dispose());
            Release(range); Release(document); if (pending == cancellation) pending = null; cancellation.Dispose(); Invalidate();
        }
        static void Release(object value) { if (value != null && Marshal.IsComObject(value)) Marshal.ReleaseComObject(value); }
    }
}
