using System;
using System.Linq;
using System.Windows.Forms;

namespace LinkOS.DocumentPhoto {
    public static class PhonePicker {
        public static string Select(IPhotoApi api, string[] devices) {
            if (devices.Length == 0) throw new InvalidOperationException("没有可用的已连接手机");
            if (devices.Length == 1) return devices[0];
            var labels = Names(api, devices);
            using (var form = new Form { Text = "选择手机", Width = 340, Height = 230, StartPosition = FormStartPosition.CenterScreen, FormBorderStyle = FormBorderStyle.FixedDialog, MinimizeBox = false, MaximizeBox = false }) {
                var list = new ListBox { Dock = DockStyle.Fill, AccessibleName = "已连接的手机" }; list.Items.AddRange(labels);
                var okay = new Button { Text = "拍照", Dock = DockStyle.Bottom, Height = 36, DialogResult = DialogResult.OK, Enabled = false };
                var cancel = new Button { Text = "取消", Dock = DockStyle.Bottom, Height = 36, DialogResult = DialogResult.Cancel };
                list.SelectedIndexChanged += (sender, e) => okay.Enabled = list.SelectedIndex >= 0;
                form.Controls.Add(list); form.Controls.Add(okay); form.Controls.Add(cancel); form.AcceptButton = okay; form.CancelButton = cancel;
                return form.ShowDialog() == DialogResult.OK && list.SelectedIndex >= 0 ? devices[list.SelectedIndex] : null;
            }
        }
        public static string[] Names(IPhotoApi api, string[] devices) {
            var labels = devices.Select(id => "手机 " + id.Substring(0, 8)).ToArray();
            try {
                var state = api.Call("GET", "/v1/status", null);
                foreach (var row in PhotoSession.Rows(state, "devices")) {
                    int index = Array.IndexOf(devices, PhotoSession.Text(row, "device_id"));
                    string name = PhotoSession.Text(row, "device_name");
                    if (index >= 0 && name.Length > 0) labels[index] = name;
                }
            } catch { }
            return labels;
        }
    }
}
