// The calling conventions of MSVC and the calling conventions, the pointer qualifiers FAR and NEAR and the COM method macros of the Windows SDK,
// given to CDT before the C and C++ files that include windows.h or use these macros or keywords,
// so that the COM methods have their return types, i.e., HRESULT in STDMETHODIMP QueryInterface(REFIID riid, void **ppv) override;,
// which the definitions of the unknown macros as empty would remove.
// The types of the Windows SDK, i.e., HRESULT or HWND, are not declared, since CDT parses the unknown names as types.
// The lines starting with // are removed before parsing.
#define __cdecl
#define _cdecl
#define __stdcall
#define _stdcall
#define __fastcall
#define __thiscall
#define __vectorcall
#define WINAPI
#define WINAPIV
#define APIENTRY
#define CALLBACK
#define PASCAL
#define FAR
#define NEAR
#define CONST const
#define STDMETHODCALLTYPE
#define STDMETHODVCALLTYPE
#define STDAPICALLTYPE
#define STDAPIVCALLTYPE
#define DECLSPEC_NOTHROW
#define COM_DECLSPEC_NOTHROW
#define STDMETHODIMP HRESULT STDMETHODCALLTYPE
#define STDMETHODIMP_(type) type STDMETHODCALLTYPE
#define IFACEMETHODIMP STDMETHODIMP
#define IFACEMETHODIMP_(type) STDMETHODIMP_(type)
#define STDMETHOD(method) virtual HRESULT STDMETHODCALLTYPE method
#define STDMETHOD_(type, method) virtual type STDMETHODCALLTYPE method
#define IFACEMETHOD(method) STDMETHOD(method) override
#define IFACEMETHOD_(type, method) STDMETHOD_(type, method) override
#define STDAPI extern "C" HRESULT STDAPICALLTYPE
#define STDAPI_(type) extern "C" type STDAPICALLTYPE
