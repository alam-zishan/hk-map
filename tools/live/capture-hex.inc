capture_hexword:
    mov w17, #8
capture_hexword_digit:
    lsr w8, w14, #28
    ldrb w8, [x13, x8]
    strb w8, [x12], #1
    lsl w14, w14, #4
    subs w17, w17, #1
    b.ne capture_hexword_digit
    mov w8, #32
    strb w8, [x12], #1
    ret
