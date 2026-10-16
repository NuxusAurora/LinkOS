#include <windows.h>
#include <mfapi.h>
#include <mfidl.h>
#include <mfvirtualcamera.h>
#include <mmsystem.h>
#include <wrl/client.h>
#include <iostream>
#include <vector>
#include <string>
#include <io.h>
#include <fcntl.h>
#include "source/VirtualCameraMediaSource.h"
using Microsoft::WRL::ComPtr;
#include "shared_audio.h"
static int fail(HRESULT hr){std::cerr<<"HRESULT "<<std::hex<<hr<<std::endl;return 1;}
static std::string utf8(const wchar_t* value){int n=WideCharToMultiByte(CP_UTF8,0,value,-1,nullptr,0,nullptr,nullptr);std::string s(n,'\0');WideCharToMultiByte(CP_UTF8,0,value,-1,s.data(),n,nullptr,nullptr);s.pop_back();return s;}
static std::string escape(const std::string& value){std::string out;for(auto c:value){if(c=='"'||c=='\\')out+='\\';if(static_cast<unsigned char>(c)>=32)out+=c;}return out;}
int wmain(int argc,wchar_t** argv){
    if(argc<2)return 2;
    if(std::wstring(argv[1]).starts_with(L"--share-"))return shared_audio::run(argc,argv);
    CoInitializeEx(nullptr,COINIT_MULTITHREADED);MFStartup(MF_VERSION);
    _setmode(_fileno(stdin),_O_BINARY);
    std::wstring mode=argv[1];
    if(mode==L"--devices"){
        std::cout<<"[";bool first=true;
        for(UINT i=0;i<waveOutGetNumDevs();i++){WAVEOUTCAPSW c{};if(waveOutGetDevCapsW(i,&c,sizeof(c))==MMSYSERR_NOERROR){if(!first)std::cout<<",";first=false;std::cout<<"{\"id\":"<<i<<",\"name\":\""<<escape(utf8(c.szPname))<<"\"}";}}
        std::cout<<"]"<<std::endl;MFShutdown();CoUninitialize();return 0;
    }
    if(mode==L"--probe"){ComPtr<IMFActivate> activate;HRESULT hr=CoCreateInstance(CLSID_VirtualCameraMediaSource,nullptr,CLSCTX_INPROC_SERVER,IID_PPV_ARGS(&activate));activate.Reset();MFShutdown();CoUninitialize();return FAILED(hr)?fail(hr):0;}
    if(mode==L"--camera" && argc==3){
        ComPtr<IMFVirtualCamera> camera;
        HRESULT hr=MFCreateVirtualCamera(MFVirtualCameraType_SoftwareCameraSource,MFVirtualCameraLifetime_Session,MFVirtualCameraAccess_CurrentUser,L"LinkOS Phone Camera",VIRTUALCAMERAMEDIASOURCE_CLSID,nullptr,0,&camera);
        if(FAILED(hr))return fail(hr);
        hr=camera->SetUINT32(VCAM_KIND,0);if(FAILED(hr))return fail(hr);
        hr=camera->SetString(LINKOS_FRAME_PATH,argv[2]);if(FAILED(hr))return fail(hr);
        hr=camera->Start(nullptr);if(FAILED(hr))return fail(hr);
        std::cout<<"ready"<<std::endl;std::string line;std::getline(std::cin,line);
        camera->Stop();camera->Remove();camera->Shutdown();camera.Reset();MFShutdown();CoUninitialize();return 0;
    }
    if(mode==L"--audio" && argc==3){
        wchar_t* end=nullptr;const auto value=wcstoul(argv[2],&end,10);if(!end || *end || value>=waveOutGetNumDevs())return 2;
        WAVEFORMATEX format{};format.wFormatTag=WAVE_FORMAT_PCM;format.nChannels=1;format.nSamplesPerSec=48000;format.wBitsPerSample=16;format.nBlockAlign=2;format.nAvgBytesPerSec=96000;
        HWAVEOUT output=nullptr;if(waveOutOpen(&output,static_cast<UINT>(value),&format,0,0,CALLBACK_NULL)!=MMSYSERR_NOERROR)return 1;
        std::vector<std::vector<char>> buffers(16,std::vector<char>(8192));std::vector<WAVEHDR> headers(16);
        for(size_t i=0;i<headers.size();i++){headers[i].lpData=buffers[i].data();headers[i].dwBufferLength=8192;if(waveOutPrepareHeader(output,&headers[i],sizeof(WAVEHDR))!=MMSYSERR_NOERROR){waveOutReset(output);waveOutClose(output);return 1;}}
        std::cout<<"ready"<<std::endl;size_t index=0;uint32_t length;
        while(std::cin.read(reinterpret_cast<char*>(&length),4)){
            if(length==0 || length>8192 || length%2)break;
            auto& h=headers[index];while(h.dwFlags&WHDR_INQUEUE)Sleep(1);
            if(!std::cin.read(h.lpData,length))break;h.dwBufferLength=length;
            if(waveOutWrite(output,&h,sizeof(WAVEHDR))!=MMSYSERR_NOERROR)break;
            index=(index+1)%headers.size();
        }
        waveOutReset(output);for(auto& h:headers)waveOutUnprepareHeader(output,&h,sizeof(WAVEHDR));waveOutClose(output);MFShutdown();CoUninitialize();return 0;
    }
    MFShutdown();CoUninitialize();return 2;
}
