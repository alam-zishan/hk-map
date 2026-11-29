// Read the script guard for the existing Ancient Basin hierarchy without changing the scene.
.p2align 2
capture_region:
    sub sp, sp, #224
    stp x19, x20, [sp, #176]
    stp x21, x22, [sp, #192]
    stp x23, x30, [sp, #208]
    mov w23, w1
    mov w20, #'G'
    ldr x8, [x0, #0x448]
    cbz x8, guard_report_status
    mov w20, #'M'
    ldr x19, [x8, #0x98]
    cbz x19, guard_report_status
    ldr x8, [x19, #16]
    cbz x8, guard_report_status
    adr x8, sample_position
    movz x9, #0x4750 // GameMap MethodInfo slot relative to sample_position
    movk x9, #0xe5, lsl #16
    ldr x1, [x8, x9]
    cbz x1, guard_report_status
    mov x0, x19
    .word 0xa7000066 // GetComponent<GameMap>
    cbz x0, guard_report_status
    mov w20, #'A'
    ldr x19, [x0, #0x80]
    cbz x19, guard_report_status
    ldr x8, [x19, #16]
    cbz x8, guard_report_status
    mov w20, #'T'
    mov x1, xzr
    .word 0xa7000067 // System.Object.GetType
    cbz x0, guard_report_status
    mov x1, xzr
    .word 0xa7000068 // System.MonoType.get_BaseType
    cbz x0, guard_report_status
    mov w20, #'C'
    mov x1, x0
    mov x0, x19
    mov w2, #1
    mov x3, xzr
    .word 0xa7000069 // Inactive region included in GetComponentsInChildren(Type, bool)
    cbz x0, guard_report_status
    ldr w22, [x0, #24]
    add x21, x0, #32
    adr x9, guard_scripts
    bl guard_copy_prefix
    adr x13, digits
    mov w14, w22
    bl capture_hexword
    cbz w22, guard_report
    // Inspect four items at a time to keep each debug record short.
    lsr w23, w23, #3
    udiv w8, w23, w22
    msub w23, w8, w22, w23
    mov w19, #4
guard_component:
    ldr x8, [x21, w23, uxtw #3]
    cbz x8, guard_component_next
    ldr x8, [x8]
    ldr x8, [x8, #16] // Il2CppClass.name
    mov w9, #32
guard_name:
    ldrb w10, [x8], #1
    cbz w10, guard_component_separator
    strb w10, [x12], #1
    subs w9, w9, #1
    b.ne guard_name
guard_component_separator:
    mov w8, #32
    strb w8, [x12], #1
guard_component_next:
    add w23, w23, #1
    cmp w23, w22
    csel w23, wzr, w23, hs
    subs w19, w19, #1
    b.ne guard_component
    b guard_report

guard_report_status:
    adr x9, guard_status
    bl guard_copy_prefix
    strb w20, [x12], #1
guard_report:
    mov w8, #10
    strb w8, [x12], #1
    mov x0, sp
    sub x1, x12, x0
    .word 0xa700006a // Debug output
    ldp x19, x20, [sp, #176]
    ldp x21, x22, [sp, #192]
    ldp x23, x30, [sp, #208]
    add sp, sp, #224
    ret

guard_copy_prefix:
    mov x12, sp
guard_copy_character:
    ldrb w8, [x9], #1
    cbz w8, guard_prefix_done
    strb w8, [x12], #1
    b guard_copy_character
guard_prefix_done:
    ret

#include "capture-hex.inc"
guard_status:
    .asciz "\nHKMAP-CAP/1 guard "
guard_scripts:
    .asciz "\nHKMAP-CAP/1 scripts "
