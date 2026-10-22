!macro LINKOS_AUDIO_DRIVER_PROMPT
  Push $0
  Push $1
  ; Quiet updater installs never show a prompt or launch a browser.
  IfSilent linkos_audio_done
  nsExec::ExecToStack /TIMEOUT=5000 '"$SYSDIR\WindowsPowerShell\v1.0\powershell.exe" -NoLogo -NoProfile -NonInteractive -ExecutionPolicy Bypass -File "$INSTDIR\check-audio-driver.ps1"'
  Pop $0
  Pop $1
  StrCmp $0 "10" 0 linkos_audio_done
  MessageBox MB_YESNO|MB_ICONQUESTION|MB_DEFBUTTON2 "仅“手机作为电脑麦克风”需要虚拟音频驱动；其他功能无需此驱动，可以跳过。$\r$\n$\r$\n未识别到虚拟音频驱动。是否查看推荐的 VB-CABLE 官网？也可自行配置其他虚拟音频驱动。" IDNO linkos_audio_done
  ; Fixed vendor landing page only. No driver payload is downloaded or bundled.
  ClearErrors
  ExecShell "open" "https://vb-audio.com/Cable/"
  IfErrors 0 linkos_audio_done
  MessageBox MB_OK|MB_ICONINFORMATION "无法打开浏览器，请访问 https://vb-audio.com/Cable/"
  linkos_audio_done:
  Pop $1
  Pop $0
!macroend
; Business state is outside the install directory and is never removed.
; Optional exact-base cache for future signed installer deltas. Failure never blocks install.
!macro NSIS_HOOK_POSTINSTALL
  CreateDirectory "$LOCALAPPDATA\dev.linkos.desktop\update-cache"
  ClearErrors
  CopyFiles /SILENT "$EXEPATH" "$LOCALAPPDATA\dev.linkos.desktop\update-cache\installer.pending"
  IfErrors linkos_cache_done
  Delete "$LOCALAPPDATA\dev.linkos.desktop\update-cache\current-installer.exe"
  Rename "$LOCALAPPDATA\dev.linkos.desktop\update-cache\installer.pending" "$LOCALAPPDATA\dev.linkos.desktop\update-cache\current-installer.exe"
  linkos_cache_done:
  !insertmacro LINKOS_AUDIO_DRIVER_PROMPT
!macroend
!macro NSIS_HOOK_POSTUNINSTALL
  DeleteRegValue HKCU "Software\Microsoft\Windows\CurrentVersion\Run" "LinkOS"
  DeleteRegKey HKCU "Software\Classes\*\shell\LinkOS.SendDrop"
  DeleteRegKey HKCU "Software\Classes\CLSID\{EA08A10B-C380-4F80-AF85-BC7D497FA541}"
!macroend
