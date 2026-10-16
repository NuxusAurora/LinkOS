// A pipe-owned mute lease. Parent exit closes stdin and restores the endpoint.
#pragma once
#include <endpointvolume.h>
namespace shared_audio {
struct MuteLock {
    HANDLE handle=nullptr;
    bool held=false;
    explicit MuteLock(const wchar_t* id) {
        if(!id)return;
        unsigned long long hash=14695981039346656037ull;
        for(const wchar_t* p=id;*p;++p){hash^=*p;hash*=1099511628211ull;}
        const auto name=L"Local\\LinkOSSharedAudioMute-"+std::to_wstring(hash);
        handle=CreateMutexW(nullptr,FALSE,name.c_str());
        if(handle){const auto result=WaitForSingleObject(handle,0);held=result==WAIT_OBJECT_0 || result==WAIT_ABANDONED;}
    }
    ~MuteLock(){if(held)ReleaseMutex(handle);if(handle)CloseHandle(handle);}
};
struct MuteRestore {
    ComPtr<IAudioEndpointVolume> volume;
    bool changed=false;
    HRESULT restore() {
        if(!changed)return S_OK;
        BOOL current=FALSE;
        auto hr=volume->GetMute(&current);
        // An explicit user unmute already released our change. Never re-mute.
        if(SUCCEEDED(hr) && current)hr=volume->SetMute(FALSE,nullptr);
        if(SUCCEEDED(hr))changed=false;
        return hr;
    }
    ~MuteRestore(){if(FAILED(restore()))std::cerr<<"Audio mute restoration failed"<<std::endl;}
};
inline int mute(int argc,wchar_t** argv,IMMDeviceEnumerator* devices) {
    const std::wstring mode=argv[1];
    if(argc<3 || (mode==L"--share-mute-restore" ? argc!=4 : argc!=3))return 2;
    if(mode==L"--share-mute-restore" && std::wstring(argv[3])!=L"0" && std::wstring(argv[3])!=L"1")return 2;
    ComPtr<IMMDevice> endpoint;auto hr=devices->GetDevice(argv[2],&endpoint);if(FAILED(hr))return error(hr);
    ComPtr<IMMEndpoint> type;EDataFlow flow=eCapture;hr=endpoint.As(&type);
    if(FAILED(hr) || FAILED(type->GetDataFlow(&flow)) || flow!=eRender)return 2;
    MuteLock lock(mode==L"--share-mute-state" ? nullptr : argv[2]);
    if(mode!=L"--share-mute-state" && !lock.held){std::cerr<<"Audio endpoint already reserved"<<std::endl;return 1;}
    MuteRestore restore;hr=endpoint->Activate(__uuidof(IAudioEndpointVolume),CLSCTX_ALL,nullptr,reinterpret_cast<void**>(restore.volume.GetAddressOf()));if(FAILED(hr))return error(hr);
    if(mode==L"--share-mute-state") {BOOL muted=FALSE;float volume=0;hr=restore.volume->GetMute(&muted);if(FAILED(hr))return error(hr);hr=restore.volume->GetMasterVolumeLevelScalar(&volume);if(FAILED(hr))return error(hr);std::cout<<"{\"muted\":"<<(muted?"true":"false")<<",\"volume\":"<<volume<<"}\n";return 0;}
    BOOL previous=FALSE;hr=restore.volume->GetMute(&previous);if(FAILED(hr))return error(hr);
    if(mode==L"--share-mute-restore") {
        if(std::wstring(argv[3])==L"0" && previous){hr=restore.volume->SetMute(FALSE,nullptr);if(FAILED(hr))return error(hr);}
        return 0;
    }
    // The parent learns the original state before any mutation, even on timeout.
    std::cout<<(previous?"STATE 1\n":"STATE 0\n")<<std::flush;
    char request[5]{};DWORD total=0;
    while(total<5){DWORD n=0;if(!ReadFile(GetStdHandle(STD_INPUT_HANDLE),request+total,5-total,&n,nullptr) || !n)return 0;total+=n;}
    if(memcmp(request,"MUTE\n",5))return 2;
    hr=restore.volume->SetMute(TRUE,nullptr);if(FAILED(hr))return error(hr);
    restore.changed=!previous;
    std::cout<<"READY\n"<<std::flush;
    int result=0;
    while(true) {
        DWORD bytes=0;
        if(!PeekNamedPipe(GetStdHandle(STD_INPUT_HANDLE),nullptr,0,nullptr,&bytes,nullptr))break;
        if(bytes){result=2;break;}
        BOOL current=FALSE;hr=restore.volume->GetMute(&current);
        if(FAILED(hr)){result=1;break;}
        if(!current){restore.changed=false;result=3;break;}
        Sleep(25);
    }
    hr=restore.restore();if(FAILED(hr))return error(hr);
    return result;
}
}
