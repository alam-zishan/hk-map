// Title-specific SDK alignment payload for the expanded map-state sampler.
#include "capture-region.h"
.text
.p2align 2
    b capture_state
#ifdef HK_MAP_CAPTURE_VISUALS
    .word 0x484b4d32 // Runtime check that both matching add-on files were loaded
    b prepare_map_visuals
#elif defined(HK_MAP_CAPTURE_COMPASS)
    .word 0x484b4d36
    .word 0xa7000080 // Tail branch to calibrate the private camera
#else
    .word 0x484b4d31
#endif

#include "capture-state.inc"
#include "capture-hex.inc"
digits:
    .ascii "0123456789abcdef"
#ifdef HK_MAP_CAPTURE_VISUALS
#include "project-visuals.inc"
#endif
