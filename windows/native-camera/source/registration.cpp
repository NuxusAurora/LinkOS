#include "pch.h"
#include <string>
extern HINSTANCE g_hInst;
extern "C" HRESULT __stdcall DllRegisterServer(){
    wchar_t path[32768]{};if(!GetModuleFileNameW(g_hInst,path,32768))return HRESULT_FROM_WIN32(GetLastError());
    std::wstring key=L"SOFTWARE\\Classes\\CLSID\\";key+=VIRTUALCAMERAMEDIASOURCE_CLSID;key+=L"\\InprocServer32";
    HKEY handle=nullptr;LSTATUS result=RegCreateKeyExW(HKEY_LOCAL_MACHINE,key.c_str(),0,nullptr,0,KEY_SET_VALUE,nullptr,&handle,nullptr);
    if(result!=ERROR_SUCCESS)return HRESULT_FROM_WIN32(result);
    result=RegSetValueExW(handle,nullptr,0,REG_SZ,reinterpret_cast<const BYTE*>(path),(static_cast<DWORD>(wcslen(path))+1)*sizeof(wchar_t));
    if(result==ERROR_SUCCESS){const wchar_t* model=L"Both";result=RegSetValueExW(handle,L"ThreadingModel",0,REG_SZ,reinterpret_cast<const BYTE*>(model),10);}
    RegCloseKey(handle);return HRESULT_FROM_WIN32(result);
}
extern "C" HRESULT __stdcall DllUnregisterServer(){std::wstring key=L"SOFTWARE\\Classes\\CLSID\\";key+=VIRTUALCAMERAMEDIASOURCE_CLSID;LSTATUS result=RegDeleteTreeW(HKEY_LOCAL_MACHINE,key.c_str());return result==ERROR_FILE_NOT_FOUND?S_OK:HRESULT_FROM_WIN32(result);}
