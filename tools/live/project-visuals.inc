// Activate only the private hierarchy after inspecting its exact native map components.
.p2align 2
prepare_map_visuals:
    sub sp, sp, #208
    stp x19, x20, [sp, #128]
    stp x21, x22, [sp, #144]
    stp x23, x24, [sp, #160]
    stp x25, x26, [sp, #176]
    stp x27, x30, [sp, #192]
    mov x19, x0 // Private root
    mov x20, x3 // Private GameMap
    mov x0, x1 // Copied region
    mov x1, x2 // MonoBehaviour type
    mov w2, #1
    mov x3, xzr
    .word 0xa7000070 // GetComponentsInChildren(Type, bool)
    cbz x0, visual_fail
    ldr x21, [x0, #24]
    cmp x21, #128
    b.hi visual_fail
    mov x22, x0 // Keep the managed array itself alive during native calls.
    mov x0, x20
    mov w1, wzr
    mov x2, xzr
    .word 0xa7000071 // Disable the private GameMap callback owner
    mov w8, #1
    strb w8, [x20, #0x111] // GameMap.displayNextArea, like native L1
    mov x23, xzr
visual_inspect:
    cmp x23, x21
    b.hs visual_activate
    add x8, x22, #32
    ldr x24, [x8, x23, lsl #3]
    cbz x24, visual_ignore
    ldr x8, [x24]
    ldr x25, [x8, #16] // Il2CppClass.name
    adr x26, visual_types
visual_find_type:
    ldrb w8, [x26]
    cbz w8, visual_remove
    mov x0, x25
    add x1, x26, #2
    .word 0xa7000072 // strcmp
    cbz w0, visual_keep
    ldrb w8, [x26]
    add x26, x26, x8
    b visual_find_type
visual_keep:
    ldrb w27, [x26, #1]
    cmp w27, #3
    b.ne visual_remember
    str x20, [x24, #0x18] // Both area-display classes refer to their GameMap here
    b visual_remember
visual_remove:
    mov x0, xzr
    mov x1, x24
    mov x2, xzr
    .word 0xa7000073 // DestroyImmediate on the inactive copied component only
visual_ignore:
    mov w27, wzr
visual_remember:
    strb w27, [sp, x23]
    add x23, x23, #1
    b visual_inspect

visual_activate:
    mov x0, x19
    mov w1, #1
    mov x2, xzr
    .word 0xa7000074 // SetActive on the private root only
    mov x23, xzr
visual_localize:
    cmp x23, x21
    b.hs visual_success
    ldrb w8, [sp, x23]
    add x9, x22, #32
    ldr x0, [x9, x23, lsl #3]
    add x23, x23, #1
    cmp w8, #1
    b.eq visual_text
    cmp w8, #2
    b.ne visual_localize
    mov x1, xzr
    .word 0xa7000075 // ChangeFontByLanguage.SetFont
    b visual_localize
visual_text:
    mov x1, xzr
    .word 0xa7000076 // SetTextMeshProGameText.UpdateText
    b visual_localize

visual_fail:
    mov w0, wzr
    b visual_restore
visual_success:
    adr x0, visual_done_text
    mov x1, #visual_done_len
    .word 0xa7000078 // Debug output
    mov w0, #1
visual_restore:
    ldp x19, x20, [sp, #128]
    ldp x21, x22, [sp, #144]
    ldp x23, x24, [sp, #160]
    ldp x25, x26, [sp, #176]
    ldp x27, x30, [sp, #192]
    add sp, sp, #208
    ret

.macro visual_type action, name
    .byte 9f - .
    .byte \action
    .asciz "\name"
9:
.endm
visual_types:
    visual_type 0, TextContainer
    visual_type 0, TextMeshPro
    visual_type 1, SetTextMeshProGameText
    visual_type 2, ChangeFontByLanguage
    visual_type 3, DisplayOnWorldMapOnly
    visual_type 3, MapNextAreaDisplay
    visual_type 0, GrubPin
    visual_type 0, RoughMapRoom
    .byte 0
visual_done_text:
    .ascii "\nHKMAP-CAP/1 clone\n"
.equ visual_done_len, . - visual_done_text
.p2align 2
