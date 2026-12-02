// Media sharing uses explicit WASAPI endpoints, shared mode and PCM in memory only.
#pragma once
#include <audioclient.h>
#include <mmdeviceapi.h>
#include <functiondiscoverykeys_devpkey.h>
#include <propvarutil.h>
#include <algorithm>
#include <array>
#include <cstdio>
namespace shared_audio {
using Microsoft::WRL::ComPtr;
struct Apartment { Apartment(){CoInitializeEx(nullptr,COINIT_MULTITHREADED);} ~Apartment(){CoUninitialize();} };
struct Client { ComPtr<IAudioClient> value; ~Client(){if(value)value->Stop();} };
inline std::string utf8(const wchar_t* s){const auto n=WideCharToMultiByte(CP_UTF8,0,s,-1,nullptr,0,nullptr,nullptr);std::string out(n,'\0');WideCharToMultiByte(CP_UTF8,0,s,-1,out.data(),n,nullptr,nullptr);if(!out.empty())out.pop_back();return out;}
inline std::string json(const std::wstring& s){std::string out;for(auto c:utf8(s.c_str())){if(c=='"'||c=='\\')out+='\\';if(static_cast<unsigned char>(c)>=32)out+=c;}return out;}
inline WAVEFORMATEX format(){WAVEFORMATEX f{};f.wFormatTag=WAVE_FORMAT_PCM;f.nChannels=2;f.nSamplesPerSec=48000;f.wBitsPerSample=16;f.nBlockAlign=4;f.nAvgBytesPerSec=192000;return f;}
inline int error(HRESULT hr){std::cerr<<"Audio HRESULT "<<std::hex<<hr<<std::endl;return 1;}
inline bool write(const BYTE* bytes,UINT32 n){std::array<BYTE,4> size{static_cast<BYTE>(n>>24),static_cast<BYTE>(n>>16),static_cast<BYTE>(n>>8),static_cast<BYTE>(n)};return fwrite(size.data(),1,4,stdout)==4 && fwrite(bytes,1,n,stdout)==n && fflush(stdout)==0;}
}
#include "shared_mute.h"
namespace shared_audio {
inline bool is_headphone(IMMDevice* device) {
    ComPtr<IPropertyStore> props;PROPVARIANT form;PropVariantInit(&form);
    const bool ok=SUCCEEDED(device->OpenPropertyStore(STGM_READ,&props)) &&
        SUCCEEDED(props->GetValue(PKEY_AudioEndpoint_FormFactor,&form)) && form.vt==VT_UI4 &&
        (form.ulVal==Headphones || form.ulVal==Headset);
    PropVariantClear(&form);return ok;
}
// Validate the actual native endpoints after the separate guardian acquired its mute leases.
// A newly enabled, unprotected external output invalidates the whole sharing route.
inline bool quiet_outputs(IMMDeviceEnumerator* devices,IMMDevice* selected,bool capture) {
    DWORD state=0;
    if(FAILED(selected->GetState(&state)) || state!=DEVICE_STATE_ACTIVE || (!capture && !is_headphone(selected)))return false;
    ComPtr<IMMDeviceCollection> list;UINT count=0;
    if(FAILED(devices->EnumAudioEndpoints(eRender,DEVICE_STATE_ACTIVE,&list)) || FAILED(list->GetCount(&count)))return false;
    for(UINT i=0;i<count;++i){
        ComPtr<IMMDevice> device;if(FAILED(list->Item(i,&device)))return false;
        if(is_headphone(device.Get()))continue;
        ComPtr<IAudioEndpointVolume> volume;BOOL muted=FALSE;
        if(FAILED(device->Activate(__uuidof(IAudioEndpointVolume),CLSCTX_ALL,nullptr,reinterpret_cast<void**>(volume.GetAddressOf()))) ||
           FAILED(volume->GetMute(&muted)) || !muted)return false;
    }
    return true;
}
inline int run(int argc,wchar_t** argv) {
    Apartment apartment;ComPtr<IMMDeviceEnumerator> devices;auto hr=CoCreateInstance(__uuidof(MMDeviceEnumerator),nullptr,CLSCTX_ALL,IID_PPV_ARGS(&devices));if(FAILED(hr))return error(hr);
    const std::wstring mode=argv[1];
    if(mode==L"--share-mute-lease" || mode==L"--share-mute-state" || mode==L"--share-mute-restore")return mute(argc,argv,devices.Get());
    if(mode==L"--share-headphone-volume"){
        if(argc!=3 && argc!=4)return 2;
        ComPtr<IMMDevice> endpoint;DWORD state=0;
        if(FAILED(devices->GetDevice(argv[2],&endpoint)) || FAILED(endpoint->GetState(&state)) ||
           state!=DEVICE_STATE_ACTIVE || !is_headphone(endpoint.Get()))return 2;
        ComPtr<IMMEndpoint> type;EDataFlow flow=eCapture;
        if(FAILED(endpoint.As(&type)) || FAILED(type->GetDataFlow(&flow)) || flow!=eRender)return 2;
        ComPtr<IAudioEndpointVolume> volume;
        hr=endpoint->Activate(__uuidof(IAudioEndpointVolume),CLSCTX_ALL,nullptr,reinterpret_cast<void**>(volume.GetAddressOf()));
        if(FAILED(hr))return error(hr);
        if(argc==4){
            wchar_t* end=nullptr;const auto number=wcstol(argv[3],&end,10);
            if(end==argv[3] || *end || number<0 || number>100)return 2;
            hr=volume->SetMasterVolumeLevelScalar(static_cast<float>(number)/100.0f,nullptr);
            if(FAILED(hr))return error(hr);
        }
        float gain=0;hr=volume->GetMasterVolumeLevelScalar(&gain);
        if(FAILED(hr))return error(hr);
        std::cout<<static_cast<int>(gain*100.0f+0.5f)<<std::endl;return 0;
    }
    if(std::wstring(argv[1])==L"--share-devices") {
        ComPtr<IMMDeviceCollection> list;hr=devices->EnumAudioEndpoints(eRender,DEVICE_STATE_ACTIVE,&list);if(FAILED(hr))return error(hr);
        UINT count=0;list->GetCount(&count);std::cout<<"[";bool first=true;
        ComPtr<IMMDevice> defaultDevice;LPWSTR defaultId=nullptr;
        if(SUCCEEDED(devices->GetDefaultAudioEndpoint(eRender,eMultimedia,&defaultDevice)))defaultDevice->GetId(&defaultId);
        for(UINT i=0;i<count;i++) {ComPtr<IMMDevice> device;ComPtr<IPropertyStore> props;LPWSTR id=nullptr;PROPVARIANT label;PropVariantInit(&label);
            if(SUCCEEDED(list->Item(i,&device)) && SUCCEEDED(device->GetId(&id)) && SUCCEEDED(device->OpenPropertyStore(STGM_READ,&props)) && SUCCEEDED(props->GetValue(PKEY_Device_FriendlyName,&label)) && label.vt==VT_LPWSTR){
                PROPVARIANT form;PropVariantInit(&form);const bool headset=SUCCEEDED(props->GetValue(PKEY_AudioEndpoint_FormFactor,&form)) && form.vt==VT_UI4 && (form.ulVal==Headphones || form.ulVal==Headset);
                if(!first)std::cout<<",";first=false;std::cout<<"{\"id\":\""<<json(id)<<"\",\"name\":\""<<json(label.pwszVal)<<"\",\"headphones\":"<<(headset?"true":"false")<<",\"default\":"<<((defaultId && wcscmp(defaultId,id)==0)?"true":"false")<<"}";PropVariantClear(&form);}
            CoTaskMemFree(id);PropVariantClear(&label);
        }CoTaskMemFree(defaultId);std::cout<<"]\n";return 0;
    }
    const bool guarded=mode==L"--share-muted-capture" || mode==L"--share-headphones";
    if(argc!=3 || (!guarded && mode!=L"--share-capture" && mode!=L"--share-play"))return 2;
    const bool capture=mode==L"--share-capture" || mode==L"--share-muted-capture";
    ComPtr<IMMDevice> endpoint;hr=devices->GetDevice(argv[2],&endpoint);if(FAILED(hr))return error(hr);
    // Render endpoints only. Never default-route if the selected endpoint disappears.
    ComPtr<IMMEndpoint> endpointType;EDataFlow flow=eCapture;hr=endpoint.As(&endpointType);if(FAILED(hr) || FAILED(endpointType->GetDataFlow(&flow)) || flow!=eRender)return 2;
    if(guarded && !quiet_outputs(devices.Get(),endpoint.Get(),capture))return 2;
    ULONGLONG checkedAt=GetTickCount64();
    auto safe=[&](){
        if(!guarded || GetTickCount64()-checkedAt<100)return true;
        checkedAt=GetTickCount64();return quiet_outputs(devices.Get(),endpoint.Get(),capture);
    };
    Client client;hr=endpoint->Activate(__uuidof(IAudioClient),CLSCTX_ALL,nullptr,reinterpret_cast<void**>(client.value.GetAddressOf()));if(FAILED(hr))return error(hr);
    auto f=format();DWORD flags=AUDCLNT_STREAMFLAGS_AUTOCONVERTPCM|AUDCLNT_STREAMFLAGS_SRC_DEFAULT_QUALITY;if(capture)flags|=AUDCLNT_STREAMFLAGS_LOOPBACK;
    hr=client.value->Initialize(AUDCLNT_SHAREMODE_SHARED,flags,1000000,0,&f,nullptr);if(FAILED(hr))return error(hr);
    _setmode(_fileno(stdin),_O_BINARY);_setmode(_fileno(stdout),_O_BINARY);
    if(capture) {
        ComPtr<IAudioCaptureClient> input;hr=client.value->GetService(IID_PPV_ARGS(&input));if(FAILED(hr))return error(hr);
        hr=client.value->Start();if(FAILED(hr))return error(hr);std::cout<<"READY\n"<<std::flush;
        // WASAPI commonly returns 10ms fragments. The transport window is four
        // packets: forwarding those fragments gave it only 40ms of audio and
        // discarded most music while awaiting Wi-Fi ACKs. Assemble losslessly
        // into 40ms PCM packets before crossing the bounded IPC/network queues.
        std::array<BYTE,7680> pcm{};UINT32 used=0;
        auto append=[&](const BYTE* bytes,UINT32 n) {
            for(UINT32 offset=0;offset<n;) {
                const UINT32 count=(std::min)(static_cast<UINT32>(pcm.size())-used,n-offset);
                if(bytes)memcpy(pcm.data()+used,bytes+offset,count);else memset(pcm.data()+used,0,count);
                used+=count;offset+=count;
                if(used==pcm.size()){if(!write(pcm.data(),used))return false;used=0;}
            }
            return true;
        };
        auto last=GetTickCount64();
        while(true) {
            if(!safe())return 2;
            UINT32 next=0;hr=input->GetNextPacketSize(&next);if(FAILED(hr))return error(hr);
            if(!next){if(GetTickCount64()-last>=40){if(!append(nullptr,7680))return 0;last=GetTickCount64();}Sleep(5);continue;}
            BYTE* bytes=nullptr;UINT32 frames=0;DWORD packetFlags=0;hr=input->GetBuffer(&bytes,&frames,&packetFlags,nullptr,nullptr);if(FAILED(hr))return error(hr);
            const bool ok=append((packetFlags&AUDCLNT_BUFFERFLAGS_SILENT)?nullptr:bytes,frames*4);
            input->ReleaseBuffer(frames);last=GetTickCount64();if(!ok)return 0;
        }
    }
    ComPtr<IAudioRenderClient> output;hr=client.value->GetService(IID_PPV_ARGS(&output));if(FAILED(hr))return error(hr);
    UINT32 capacity=0;client.value->GetBufferSize(&capacity);hr=client.value->Start();if(FAILED(hr))return error(hr);std::cout<<"READY\n"<<std::flush;
    std::array<BYTE,7680> bytes{};
    if(guarded)setvbuf(stdin,nullptr,_IONBF,0);
    while(true) {
        // Even a silent peer must stop owning the route after an unsafe hot-plug.
        if(guarded) {
            DWORD available=0;
            while(available<4) {
                if(!safe())return 2;
                if(!PeekNamedPipe(GetStdHandle(STD_INPUT_HANDLE),nullptr,0,nullptr,&available,nullptr))return 0;
                if(available<4)Sleep(5);
            }
        }
        std::array<BYTE,4> size{};if(fread(size.data(),1,4,stdin)!=4)return 0;
        const UINT32 n=(size[0]<<24)|(size[1]<<16)|(size[2]<<8)|size[3];if(n<4 || n>bytes.size() || n%4 || fread(bytes.data(),1,n,stdin)!=n)return 2;
        for(UINT32 offset=0;offset<n/4;) {
            if(!safe())return 2;
            UINT32 padding=0;hr=client.value->GetCurrentPadding(&padding);if(FAILED(hr))return error(hr);
            const UINT32 count=(std::min)(capacity-padding,n/4-offset);if(!count){Sleep(3);continue;}
            BYTE* buffer=nullptr;hr=output->GetBuffer(count,&buffer);if(FAILED(hr))return error(hr);memcpy(buffer,bytes.data()+offset*4,count*4);
            hr=output->ReleaseBuffer(count,0);if(FAILED(hr))return error(hr);offset+=count;
        }
    }
}
}
