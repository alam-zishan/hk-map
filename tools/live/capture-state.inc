// x0 HeroController, w1 capture ID, x2 ASCII room, w3 room length.
#ifdef HK_MAP_CAPTURE_COMPASS
#define CAPTURE_STATE_LINK 136
#define CAPTURE_STATE_FRAME 192
#define CAPTURE_STATE_ARGS 144
#else
#define CAPTURE_STATE_LINK 120
#define CAPTURE_STATE_FRAME 160
#define CAPTURE_STATE_ARGS 128
#endif
.p2align 2
capture_state:
    ldr x8, [x0, #0x448] // HeroController.gm
    cbz x8, capture_state_return
    ldr x8, [x8, #0xb8] // GameManager.sm
    cbz x8, capture_state_return
    ldr w8, [x8, #0x1c] // SceneManager.mapZone
#ifdef HK_MAP_CAPTURE_COMPASS
    map_region w8, w6
#else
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
    ldrb w16, [x8, #0xb10] // PlayerData.mapAbyss
    ldrb w8, [x8, #0xb0a] // PlayerData.mapWaterways
    cmp w6, #HK_MAP_WATERWAYS
    csel w16, w8, w16, eq
    cmp w6, #0
    csel w16, w16, wzr, ne
    sub sp, sp, #CAPTURE_STATE_FRAME
    str w6, [sp, #132]
    str x4, [sp, #176]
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
    mov w2, w6
    orr x3, x11, x10, lsl #32
    orr x3, x3, x6, lsl #56
#endif
    .word 0xa700005c // Project the native marker from the currently mapped room
    mov x5, x0
    ldp x1, x2, [sp, #CAPTURE_STATE_ARGS]
    ldp w3, w10, [sp, #CAPTURE_STATE_ARGS + 16]
    ldp w11, w16, [sp, #CAPTURE_STATE_ARGS + 24]
capture_marker_ready:
#endif
    mov x12, sp
    adr x9, capture_state_prefix
    bl capture_copy_string
    adr x13, digits
    mov w14, w1
    bl capture_hexword
    adr x9, capture_basin_name
#ifdef HK_MAP_CAPTURE_COMPASS
    ldr w6, [sp, #132]
    adr x8, capture_waterways_name
    cmp w6, #HK_MAP_WATERWAYS
    csel x9, x8, x9, eq
    adr x8, capture_unknown_name
    cmp w6, #0
    csel x9, x8, x9, eq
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
    mov w8, #10
    sturb w8, [x12, #-1]
    b capture_log_state
capture_no_marker:
#endif
    adr x9, capture_no_position
    bl capture_copy_string
capture_log_state:
#ifdef HK_MAP_CAPTURE_COMPASS
    mov w3, w1 // Unity frame
    ldr x0, [sp, #176] // main module base
    mov x1, sp
    sub x2, x12, x1
    stp w3, w2, [sp, #184]
    .word 0xa7000084 // Publish the complete snapshot over loopback
    ldp w8, w1, [sp, #184]
    tst w8, #7
    b.ne capture_state_done
    mov x0, sp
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
capture_basin_name:
    .asciz "Ancient_Basin "
#ifdef HK_MAP_CAPTURE_COMPASS
capture_waterways_name:
    .asciz "Royal_Waterways "
capture_unknown_name:
    .asciz "Unknown "
#endif
capture_no_position:
    .asciz " - -\n"
.p2align 2
