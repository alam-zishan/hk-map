// Prove loopback from Hollow Knight using Unity's existing SDK socket service.
.p2align 2
capture_region:
    stp x19, x20, [sp, #-48]!
    str x30, [sp, #16]
    adr x8, sample_position
    movz x9, #0x8b8c // Unity socket-ready flag relative to sample_position
    movk x9, #0xe9, lsl #16
    ldrb w8, [x8, x9]
    mov w20, #'I' // Unity has not initialized its socket service
    cbz w8, socket_report

    mov w0, #2 // AF_INET
    mov w1, #1 // SOCK_STREAM
    mov w2, wzr
    .word 0xa7000060 // nn::socket::Socket
    mov w20, #'S' // Socket creation failed
    tbnz w0, #31, socket_report
    mov w19, w0
    adr x1, socket_address
    mov w2, #16
    .word 0xa7000061 // nn::socket::Connect
    mov w20, #'C' // Loopback connect failed
    cbnz w0, socket_close

    mov w0, w19
    adr x1, socket_message
    mov w2, #socket_message_len
    mov w3, wzr
    .word 0xa7000062 // nn::socket::Send
    mov x8, #socket_message_len
    cmp x0, x8
    mov w20, #'E' // Write did not complete
    mov w8, #'O' // Exact write complete
    csel w20, w8, w20, eq
socket_close:
    mov w0, w19
    .word 0xa7000063 // nn::socket::Close
socket_report:
    adr x8, socket_log_marker
    ldr x9, [x8]
    ldr w10, [x8, #8]
    ldrb w11, [x8, #12]
    str x9, [sp, #24]
    str w10, [sp, #32]
    strb w11, [sp, #36]
    strb w20, [sp, #37]
    mov w8, #10
    strb w8, [sp, #38]
    add x0, sp, #24
    mov w1, #15
    .word 0xa7000064 // Debug output
    ldr x30, [sp, #16]
    ldp x19, x20, [sp], #48
    ret

socket_address:
    .byte 16, 2, 0xa6, 0xba, 127, 0, 0, 1 // 127.0.0.1:42682
    .quad 0
socket_message:
    .ascii "HKMAP-TCP/1 hi\n"
.equ socket_message_len, . - socket_message
socket_log_marker:
    .ascii "\nHKMAP-NET/1 "
