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
!macroend
!macro NSIS_HOOK_POSTUNINSTALL
  DeleteRegValue HKCU "Software\Microsoft\Windows\CurrentVersion\Run" "LinkOS"
  DeleteRegKey HKCU "Software\Classes\*\shell\LinkOS.SendDrop"
  DeleteRegKey HKCU "Software\Classes\CLSID\{EA08A10B-C380-4F80-AF85-BC7D497FA541}"
!macroend
