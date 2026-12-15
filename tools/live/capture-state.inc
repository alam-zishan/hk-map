// x0 HeroController, w1 capture ID, x2 ASCII room, w3 room length.
#ifdef HK_MAP_CAPTURE_COMPASS
#define CAPTURE_STATE_LINK 200
#define CAPTURE_STATE_FRAME 768
#define CAPTURE_STATE_ARGS 208
#else
#define CAPTURE_STATE_LINK 120
#define CAPTURE_STATE_FRAME 160
#define CAPTURE_STATE_ARGS 128
#endif
.p2align 2
capture_state:
#ifdef HK_MAP_CAPTURE_COMPASS
    movz x7, #HK_MAP_ACTIVE & 0xffff
    movk x7, #HK_MAP_ACTIVE >> 16, lsl #16
    add x7, x4, x7
    ldp w6, w16, [x7, #HK_MAP_ACTIVE_SLOT]
#else
    ldr x8, [x0, #0x448] // HeroController.gm
    cbz x8, capture_state_return
    ldr x8, [x8, #0xb8] // GameManager.sm
    cbz x8, capture_state_return
    ldr w8, [x8, #0x1c] // SceneManager.mapZone
    cmp w8, #19 // Abyss
    ccmp w8, #29, #4, ne // Lower Tram
#ifdef HK_MAP_CAPTURE_PROJECT
    cset w6, eq
#else
    b.ne capture_state_return
#endif
#endif
    ldr x8, [x0, #0x480] // HeroController.playerData
    cbz x8, capture_state_return
    ldr x9, [x8, #0xac8] // PlayerData.scenesMapped
    cbz x9, capture_state_return
    ldr w10, [x8, #0x18] // PlayerData.profileID
    ldr w11, [x9, #0x1c] // List<string>._version
#ifdef HK_MAP_CAPTURE_COMPASS
    sub sp, sp, #CAPTURE_STATE_FRAME
    stp x4, x7, [sp, #184]
    stp xzr, xzr, [sp, #64]
    stp xzr, xzr, [sp, #80]
    str xzr, [sp, #96]
    str xzr, [sp, #128]
    // The projector owns [0,32), [64,136) and [168,184). Pack five words
    // into the gap, adjacent to the existing layout for one atomic sample.
    ldr w14, [x8, #0x60] // geo
    str w14, [sp, #44]
    ldp w9, w15, [x8, #0x2c] // health, maxHealth
    ldp w12, w13, [x8, #0x34] // maxHealthBase, healthBlue
    bfi w15, w12, #8, #8
    bfi w15, w13, #16, #8
    ldp w12, w13, [x8, #0x64] // maxMP, MPCharge
    bfi w12, w13, #16, #16
    ldp w13, w17, [x8, #0x6c] // MPReserve, MPReserveMax
    stp w15, w12, [sp, #48]
    stp w13, w17, [sp, #56]
    ldrb w14, [x8, #0x74] // soulLimited
    stp w9, w14, [sp, #104]
    ldr x9, [x8, #0xf0] // shadeMapPos.xy
    ldr x14, [x8, #0xc0] // shadeScene
    stp x9, x14, [sp, #112]
#else
    ldrb w16, [x8, #0xb10] // PlayerData.mapAbyss
#ifdef HK_MAP_CAPTURE_PROJECT
    and w16, w16, w6 // Invalidate the Basin snapshot when the player leaves the area.
    sub sp, sp, #CAPTURE_STATE_FRAME
#else
    sub sp, sp, #128
#endif
#endif
    str x30, [sp, #CAPTURE_STATE_LINK]
#ifdef HK_MAP_CAPTURE_PROJECT
    mov x5, #-1
    cbz w16, capture_marker_ready
    stp x1, x2, [sp, #CAPTURE_STATE_ARGS]
    stp w3, w10, [sp, #CAPTURE_STATE_ARGS + 16]
    stp w11, w16, [sp, #CAPTURE_STATE_ARGS + 24]
    mov x1, x0
    mov x0, x4 // Main module base
#ifdef HK_MAP_CAPTURE_COMPASS
    add x4, sp, #64
    mov w2, w6
    ldr w3, [x7, #HK_MAP_SAVE_EPOCH - HK_MAP_ACTIVE]
    orr x3, x11, x3, lsl #32
    orr x3, x3, x6, lsl #56
#endif
    .word 0xa700005c // Project the native marker from the currently mapped room
    mov x5, x0
    ldp x1, x2, [sp, #CAPTURE_STATE_ARGS]
    ldp w3, w10, [sp, #CAPTURE_STATE_ARGS + 16]
    ldp w11, w16, [sp, #CAPTURE_STATE_ARGS + 24]
capture_marker_ready:
#endif
#ifdef HK_MAP_CAPTURE_COMPASS
    add x12, sp, #256 // Up to 512 bytes for names, position and map layout.
#else
    mov x12, sp
#endif
    adr x9, capture_state_prefix
    bl capture_copy_string
    adr x13, digits
    mov w14, w1
    bl capture_hexword
#ifdef HK_MAP_CAPTURE_COMPASS
    ldr x7, [sp, #192]
    ldr w8, [x7, #HK_MAP_ACTIVE_ROOT]
    adr x9, capture_unknown_name
    add x7, x7, #HK_MAP_ACTIVE_NAME
    cmp w8, #0
    csel x9, x7, x9, ne
#else
    adr x9, capture_basin_name
#endif
    bl capture_copy_string
capture_copy_room:
    ldrb w8, [x2], #1
    strb w8, [x12], #1
    subs w3, w3, #1
    b.ne capture_copy_room
    mov w8, #32
    strb w8, [x12], #1
    mov w14, w10
    bl capture_hexword
    mov w14, w11
    bl capture_hexword
    and w16, w16, #1
    add w16, w16, #48
    strb w16, [x12], #1
#ifdef HK_MAP_CAPTURE_PROJECT
    cmn x5, #1
    b.eq capture_no_marker
    mov w8, #32
    strb w8, [x12], #1
    mov w14, w5
    bl capture_hexword
    lsr x14, x5, #32
    bl capture_hexword
#ifndef HK_MAP_CAPTURE_COMPASS
    mov w8, #10
    sturb w8, [x12, #-1]
#endif
    b capture_log_state
capture_no_marker:
#endif
    adr x9, capture_no_position
    bl capture_copy_string
capture_log_state:
#ifdef HK_MAP_CAPTURE_COMPASS
    ldr x7, [sp, #192]
    ldr w14, [x7, #HK_MAP_ACTIVE_ZONE]
    bl capture_hexword
    ldr w14, [x7, #HK_MAP_ACTIVE_ROOT]
    bl capture_hexword
    ldr w14, [x7, #HK_MAP_SAVE_EPOCH - HK_MAP_ACTIVE]
    bl capture_hexword
    add x9, sp, #44
    mov w10, #19
capture_layout:
    ldr w14, [x9], #4
    bl capture_hexword
    subs w10, w10, #1
    b.ne capture_layout
    add x9, x7, #HK_MAP_PREFETCH - HK_MAP_ACTIVE
    mov w10, #7
capture_tile:
    ldr w14, [x9], #4
    bl capture_hexword
    subs w10, w10, #1
    b.ne capture_tile
    .word 0xa7000086 // Append two bounded scene names (Shade and mapped sprite).
    mov w3, w1 // Unity frame
    ldr x0, [sp, #184] // main module base
    add x1, sp, #256
    sub x2, x12, x1
    stp w3, w2, [sp, #240]
    .word 0xa7000084 // Publish the complete snapshot over loopback
    ldp w8, w1, [sp, #240]
    tst w8, #7
    b.ne capture_state_done
    add x0, sp, #256
#else
    mov x0, sp
    sub x1, x12, x0
#endif
    .word 0xa700003e // Debug output
capture_state_done:
    ldr x30, [sp, #CAPTURE_STATE_LINK]
#ifdef HK_MAP_CAPTURE_PROJECT
    add sp, sp, #CAPTURE_STATE_FRAME
#else
    add sp, sp, #128
#endif
capture_state_return:
    ret
capture_copy_string:
    ldrb w8, [x9], #1
    cbz w8, capture_copy_done
    strb w8, [x12], #1
    b capture_copy_string
capture_copy_done:
    ret
capture_state_prefix:
    .asciz "\nHKMAP-CAPTURE/1 "
#ifdef HK_MAP_CAPTURE_COMPASS
capture_unknown_name:
    .asciz "Unknown "
capture_no_position:
    .asciz " - - "
#else
capture_basin_name:
    .asciz "Ancient_Basin "
capture_no_position:
    .asciz " - -\n"
#endif
.p2align 2
