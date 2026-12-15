// Build 155C8506C654FB4DB14CC3AA668D029E, AArch64.
#include "capture-region.h"
.text
.p2align 2
sample_position:
    sub sp, sp, #160
    stp x0, x1, [sp]
    str x30, [sp, #16]

    .word 0xa7000001 // UnityEngine.Time.get_frameCount
#if defined(HK_MAP_STATE_PROBE) || defined(HK_MAP_CAPTURE_PROBE)
    str w0, [sp, #120]
#endif
#ifdef HK_MAP_CAPTURE_PACED
capture_drain_call:
    bl capture_drain
    ldr w0, [sp, #120]
#endif
#ifdef HK_MAP_CAPTURE_COMPASS
    tst w0, #1
#else
    tst w0, #7
#endif
    b.ne resume_update

    ldr x0, [sp]
    mov x1, xzr
    .word 0xa7000002 // Component.get_transform
    cbz x0, resume_update
    ldr x9, [x0, #16]
    cbz x9, resume_update
    mov x1, xzr
    .word 0xa7000003 // Transform.get_position
    stp s0, s1, [sp, #24]

    mov x0, xzr
    .word 0xa7000004 // SceneManager.GetActiveScene
    cbz w0, resume_update
    mov w1, w0
    mov x0, xzr
    mov x2, xzr
    .word 0xa7000005 // Scene.GetNameInternal
    cbz x0, resume_update
    ldr w9, [x0, #16]
    sub w10, w9, #1
    cmp w10, #47
    b.hi resume_update
    add x11, x0, #20

    add x12, sp, #32
    adr x13, prefix
    ldr x14, [x13]
    str x14, [x12], #8
    ldr w14, [x13, #8]
    str w14, [x12], #4
    ldrb w14, [x13, #12]
    strb w14, [x12], #1

    adr x13, digits
    ldp w14, w15, [sp, #24]
    mov w16, #2
hex_word:
    mov w17, #8
hex_digit:
    lsr w8, w14, #28
    ldrb w8, [x13, x8]
    strb w8, [x12], #1
    lsl w14, w14, #4
    subs w17, w17, #1
    b.ne hex_digit
    mov w8, #32
    strb w8, [x12], #1
    mov w14, w15
    subs w16, w16, #1
    b.ne hex_word

room_character:
    ldrh w8, [x11], #2
    sub w10, w8, #33
    cmp w10, #93
    b.hi resume_update
    strb w8, [x12], #1
    subs w9, w9, #1
    b.ne room_character

    add x0, sp, #32
    sub x1, x12, x0
#ifdef HK_MAP_CAPTURE_FEED
    sub w8, w1, #31 // HKMAP-LIVE/1 prefix and both hex coordinates
    str w8, [sp, #124]
#endif
#ifdef HK_MAP_CAPTURE_COMPASS
    ldr w8, [sp, #120]
    tst w8, #7
    b.ne position_capture_state
#endif
    .word 0xa7000006 // nnSdk's existing svcOutputDebugString thunk
#ifdef HK_MAP_CAPTURE_PROBE
position_capture_state:
#ifdef HK_MAP_CAPTURE_FEED
#ifdef HK_MAP_CAPTURE_PROJECT
    adr x4, sample_position
    movz x8, #0x3800
    movk x8, #0x171, lsl #16
    sub x4, x4, x8
    movz x8, #0x68bc // SDK payload marker relative to main
    movk x8, #0x30f, lsl #16
    ldr w8, [x4, x8]
#ifdef HK_MAP_CAPTURE_VISUALS
    movz w9, #0x4d32
#elif defined(HK_MAP_CAPTURE_COMPASS)
    movz w9, #0x4d37
#else
    movz w9, #0x4d31
#endif
    movk w9, #0x484b, lsl #16
    cmp w8, w9
    b.ne resume_update
#ifdef HK_MAP_CAPTURE_COMPASS
    movz x8, #0xb5b4 // subsdk0 capture payload marker relative to main
    movk x8, #0x294, lsl #16
    ldr w8, [x4, x8]
    cmp w8, w9
    b.ne resume_update
    mov x8, #0x2860 // rtld resolver marker below main
    sub x8, x4, x8
    ldr w8, [x8]
    cmp w8, w9
    b.ne resume_update
    str x4, [sp, #128]
    mov x0, x4
    ldr x1, [sp]
    ldr w2, [sp, #120]
    .word 0xa7000085 // Resolve the native Quick Map selection headlessly.
    ldr x0, [sp, #128]
    ldr x1, [sp]
    .word 0xa7000089 // Choose the next owned area after the current capture.
    ldr x4, [sp, #128]
#endif
    ldp s0, s1, [sp, #24]
#endif
    ldr w1, [sp, #120]
    ldr x0, [sp]
    add x2, sp, #63
    ldr w3, [sp, #124]
capture_state_call:
#ifdef HK_MAP_CAPTURE_PROJECT
    .word 0xa700005d // SDK capture-state entry
#else
    bl capture_state
#endif
#endif
    ldr w1, [sp, #120]
#if defined(HK_MAP_CAPTURE_COMPASS)
    tst w1, #7 // Preserve the image capture check interval.
#elif defined(HK_MAP_HIDDEN_CAPTURE) || defined(HK_MAP_CAPTURE_GUARD) || defined(HK_MAP_CAPTURE_PINNED)
    tst w1, #31
#else
    tst w1, #255
#endif
    b.ne resume_update
    ldr x0, [sp]
capture_region_call:
    bl capture_region
    b resume_update
#endif
#ifdef HK_MAP_STATE_PROBE
    ldr w8, [sp, #120]
    tst w8, #31
    b.ne resume_update
    ldr x0, [sp]
    ldr x10, [x0, #0x480] // HeroController.playerData
    cbz x10, resume_update

    // Read active save, zone, bench, Quill and Compass candidates directly.
    ldr w8, [x10, #0x18] // PlayerData.profileID
    ldr w9, [x10, #0x98] // PlayerData.mapZone
    stp w8, w9, [sp, #128]
    ldrb w8, [x10, #0x8c] // atBench
    ldrb w9, [x10, #0x158] // hasQuill
    orr w8, w8, w9, lsl #1
    ldrb w9, [x10, #0x3db] // equippedCharm_1
    orr w8, w8, w9, lsl #2
    ldrb w9, [x10, #0xb00] // hasMap
    orr w8, w8, w9, lsl #3
    str w8, [sp, #136]

    add x13, x10, #0xb03 // mapDirtmouth through mapAbyss
    mov w16, #0
    mov w8, #0
map_flag:
    ldrb w9, [x13], #1
    lsl w9, w9, w16
    orr w8, w8, w9
    add w16, w16, #1
    cmp w16, #14
    b.lo map_flag
    str w8, [sp, #140]

    ldr x8, [x10, #0xac0] // scenesVisited
    ldr x9, [x10, #0xac8] // scenesMapped
    cbz x8, resume_update
    cbz x9, resume_update
    ldr w8, [x8, #0x18] // List<string>._size
    ldp w9, w13, [x9, #0x18] // _size and _version
    stp w8, w9, [sp, #144]
    str w13, [sp, #152]
    ldr x11, [x10, #0xc0] // shadeScene

    add x12, sp, #32
    adr x13, map_prefix
    ldr x14, [x13]
    str x14, [x12], #8
    ldr w14, [x13, #8]
    str w14, [x12], #4
    ldrb w14, [x13, #12]
    strb w14, [x12], #1
    adr x13, digits
    add x15, sp, #128
    mov w16, #7
map_word:
    ldr w14, [x15], #4
    mov w17, #8
map_digit:
    lsr w8, w14, #28
    ldrb w8, [x13, x8]
    strb w8, [x12], #1
    lsl w14, w14, #4
    subs w17, w17, #1
    b.ne map_digit
    mov w8, #32
    strb w8, [x12], #1
    subs w16, w16, #1
    b.ne map_word
    cbz x11, no_shade_scene
    ldr w9, [x11, #16]
    sub w10, w9, #1
    cmp w10, #47
    b.hi no_shade_scene
    add x11, x11, #20
shade_scene_character:
    ldrh w8, [x11], #2
    sub w10, w8, #33
    cmp w10, #93
    b.hi resume_update
    strb w8, [x12], #1
    subs w9, w9, #1
    b.ne shade_scene_character
    b log_map_state
no_shade_scene:
    mov w8, #45
    strb w8, [x12], #1
log_map_state:
    mov w8, #10
    strb w8, [x12], #1
    add x0, sp, #32
    sub x1, x12, x0
    .word 0xa7000008
#endif

resume_update:
    ldp x0, x1, [sp]
    ldr x30, [sp, #16]
    add sp, sp, #160
    .word 0xfc1b0fe8 // Original first instruction of HeroController.Update
    .word 0xa7000007

prefix:
    .ascii "HKMAP-LIVE/1 "
digits:
    .ascii "0123456789abcdef"

#ifdef HK_MAP_STATE_PROBE
map_prefix:
    .ascii "\nHKMAP-MAP/1 "

.p2align 2
bench_update:
    // Preserve the call and return value of the original GameManager wrapper.
    ldr x0, [x0, #0xe8] // GameManager.playerData
    mov x1, xzr
    stp xzr, x30, [sp, #-16]!
    .word 0xa7000009 // PlayerData.UpdateGameMap
    str x0, [sp]
    adr x0, bench_unchanged
    adr x1, bench_changed
    ldr w8, [sp]
    tst w8, #1
    csel x0, x1, x0, ne
    mov x1, #17
    .word 0xa700000a // nnSdk debug thunk
    ldp x0, x30, [sp], #16
    ret
bench_unchanged:
    .ascii "\nHKMAP-BENCH/1 0\n"
bench_changed:
    .ascii "\nHKMAP-BENCH/1 1\n"
#endif

#ifdef HK_MAP_CAPTURE_PROBE
#ifdef HK_MAP_SOCKET_PROBE
#include "socket-probe.S"
#elif defined(HK_MAP_CAPTURE_GUARD)
#include "guard-probe.S"
#else
#include "capture.S"
#endif

#ifdef HK_MAP_CAPTURE_COMPASS
// SDK sampler helpers. Stack slots belong to capture_state.
.org 0x748
    stp x0, x1, [sp]
    stp x2, x3, [sp, #16]
    str x30, [sp, #168]
    mov x5, xzr
    .word 0xa7000087 // Project live position.
    str x0, [sp, #176]
    ldp x0, x1, [sp]
    ldp x2, x3, [sp, #16]
    add x4, sp, #64
    ldr x7, [sp, #192]
    ldr x5, [x7, #HK_MAP_SCAN_ROOM - HK_MAP_ACTIVE]
    cbz x5, scan_done
    fmov s0, wzr
    fmov s1, wzr
    .word 0xa7000088 // Project one scene from scenesMapped.
scan_done:
    ldp x30, x0, [sp, #168]
    ret

.org 0x790
    add x11, sp, #120
    mov w15, #2
scan_name:
    ldr x9, [x11], #8
    cbz x9, scan_absent
    ldr w10, [x9, #16]
    sub w8, w10, #1
    cmp w8, #47
    b.hi scan_absent
    add x9, x9, #20
scan_copy:
    ldrh w8, [x9], #2
    strb w8, [x12], #1
    subs w10, w10, #1
    b.ne scan_copy
    b scan_next
scan_absent:
    mov w8, #45
    strb w8, [x12], #1
scan_next:
    mov w8, #32
    strb w8, [x12], #1
    subs w15, w15, #1
    b.ne scan_name
    mov w8, #10
    sturb w8, [x12, #-1]
    ret
#endif

// This section is for the builder. Eden only loads the .text instructions.
.section .hkmap_flow, "", %progbits
.long capture_region_call - sample_position
.long capture_region - sample_position
.long resume_update - sample_position
#ifdef HK_MAP_CAPTURE_FEED
.long capture_state_call - sample_position
#ifdef HK_MAP_CAPTURE_PROJECT
.long 0
#else
.long capture_state - sample_position
#endif
#endif
#ifdef HK_MAP_CAPTURE_PACED
.long capture_drain_call - sample_position
.long capture_drain - sample_position
#endif
#endif
