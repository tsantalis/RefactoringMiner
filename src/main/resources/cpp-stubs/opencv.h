// The dispatch macros of OpenCV, given to CDT before the C++ files that use them, since its headers are not available.
// CV_CPU_DISPATCH(fn, args, modes) calls fn with the parenthesized args in the optimization of the running CPU,
// i.e., CV_CPU_DISPATCH(ScharrDerivInvoker_SIMD, (src, dst, range), CV_CPU_DISPATCH_MODES_ALL); calls ScharrDerivInvoker_SIMD(src, dst, range),
// like the baseline branch of opencv2/core/cv_cpu_dispatch.h.
// The lines starting with // are removed before parsing.
#define CV_CPU_DISPATCH(fn, args, ...) fn args
