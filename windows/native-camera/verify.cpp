// Isolated native regression: no camera registration or audio device changes.
#include "source/pch.h"
#include <wincodec.h>
#include <vector>
#include <iostream>
#include <algorithm>
static void check(HRESULT value){if(FAILED(value))throw winrt::hresult_error(value);}
int wmain(int argc,wchar_t** argv){
    if(argc!=3)return 2;
    try{
        check(CoInitializeEx(nullptr,COINIT_MULTITHREADED));check(MFStartup(MF_VERSION));
        HMODULE module=LoadLibraryW(argv[1]);if(!module)return 1;
        using Factory=HRESULT(__stdcall*)(REFCLSID,REFIID,void**);
        auto factory=reinterpret_cast<Factory>(GetProcAddress(module,"DllGetClassObject"));if(!factory)return 1;
        wil::com_ptr_nothrow<IClassFactory> classFactory;check(factory(CLSID_VirtualCameraMediaSource,IID_PPV_ARGS(&classFactory)));
        wil::com_ptr_nothrow<IMFActivate> activate;check(classFactory->CreateInstance(nullptr,IID_PPV_ARGS(&activate)));
        check(activate->SetString(LINKOS_FRAME_PATH,argv[2]));
        wil::com_ptr_nothrow<IMFMediaSourceEx> source;check(activate->ActivateObject(IID_PPV_ARGS(&source)));
        wil::com_ptr_nothrow<IMFAttributes> attrs;check(source->GetSourceAttributes(&attrs));wil::unique_cotaskmem_string path;UINT32 size;check(attrs->GetAllocatedString(LINKOS_FRAME_PATH,&path,&size));if(wcscmp(path.get(),argv[2]))return 1;
        wil::com_ptr_nothrow<IMFPresentationDescriptor> presentation;check(source->CreatePresentationDescriptor(&presentation));DWORD count=0;check(presentation->GetStreamDescriptorCount(&count));if(count!=1)return 1;
        // MF callbacks may still reference this DLL until MFShutdown drains work queues.
        check(activate->ShutdownObject());source.reset();check(activate->DetachObject());activate.reset();classFactory.reset();attrs.reset();presentation.reset();
        wil::com_ptr_nothrow<IMFMediaType> type;check(MFCreateMediaType(&type));check(type->SetGUID(MF_MT_SUBTYPE,MFVideoFormat_RGB32));check(MFSetAttributeSize(type.get(),MF_MT_FRAME_SIZE,128,96));
        SimpleFrameGenerator generator;check(generator.Initialize(type.get()));generator.framePath=argv[2];std::vector<BYTE> pixels(128*96*4,255);
        DeleteFileW(argv[2]);check(generator.CreateFrame(pixels.data(),static_cast<DWORD>(pixels.size()),128*4,0xffffff));if(std::any_of(pixels.begin(),pixels.end(),[](BYTE b){return b!=0;}))return 1;
        wil::com_ptr_nothrow<IWICImagingFactory> wic;check(CoCreateInstance(CLSID_WICImagingFactory,nullptr,CLSCTX_INPROC_SERVER,IID_PPV_ARGS(&wic)));
        wil::com_ptr_nothrow<IWICStream> stream;check(wic->CreateStream(&stream));check(stream->InitializeFromFilename(argv[2],GENERIC_WRITE));
        wil::com_ptr_nothrow<IWICBitmapEncoder> encoder;check(wic->CreateEncoder(GUID_ContainerFormatJpeg,nullptr,&encoder));check(encoder->Initialize(stream.get(),WICBitmapEncoderNoCache));
        wil::com_ptr_nothrow<IWICBitmapFrameEncode> frame;check(encoder->CreateNewFrame(&frame,nullptr));check(frame->Initialize(nullptr));check(frame->SetSize(80,40));WICPixelFormatGUID format=GUID_WICPixelFormat24bppBGR;check(frame->SetPixelFormat(&format));std::vector<BYTE> input(80*40*3,0);for(size_t i=0;i<input.size();i+=3)input[i]=240;check(frame->WritePixels(40,80*3,static_cast<UINT>(input.size()),input.data()));check(frame->Commit());check(encoder->Commit());frame.reset();encoder.reset();stream.reset();
        check(generator.CreateFrame(pixels.data(),static_cast<DWORD>(pixels.size()),128*4,0xffffff));if(pixels[(48*128+64)*4]<200 || pixels[0]!=0)return 1;
        HANDLE file=CreateFileW(argv[2],FILE_WRITE_ATTRIBUTES,FILE_SHARE_READ|FILE_SHARE_WRITE|FILE_SHARE_DELETE,nullptr,OPEN_EXISTING,0,nullptr);FILETIME now;GetSystemTimeAsFileTime(&now);ULARGE_INTEGER old;old.LowPart=now.dwLowDateTime;old.HighPart=now.dwHighDateTime;old.QuadPart-=30000000ULL;FILETIME modified{old.LowPart,old.HighPart};SetFileTime(file,nullptr,nullptr,&modified);CloseHandle(file);
        check(generator.CreateFrame(pixels.data(),static_cast<DWORD>(pixels.size()),128*4,0xffffff));if(std::any_of(pixels.begin(),pixels.end(),[](BYTE b){return b!=0;}))return 1;
        DeleteFileW(argv[2]);type.reset();wic.reset();MFShutdown();FreeLibrary(module);CoUninitialize();std::cout<<"PASS COM activation, read-only source attributes, JPEG scaling, black missing/stale input"<<std::endl;return 0;
    }catch(const winrt::hresult_error& error){std::cerr<<std::hex<<error.code().value<<std::endl;DeleteFileW(argv[2]);return 1;}
}
