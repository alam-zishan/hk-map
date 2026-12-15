// Capture a native area map into a private Unity camera target.
// x0 is HeroController and w1 is Time.frameCount.
#ifdef HK_MAP_CAPTURE_COMPASS
#define HK_MAP_CAPTURE_WIDTH 1920
#define HK_MAP_CAPTURE_HEIGHT 1080
#else
#define HK_MAP_CAPTURE_WIDTH 640
#define HK_MAP_CAPTURE_HEIGHT 360
#endif
#if defined(HK_MAP_HIDDEN_CAPTURE) || defined(HK_MAP_CAPTURE_PINNED)
#define HK_MAP_CAPTURE_CACHE
#endif
#ifdef HK_MAP_CAPTURE_VISUALS
.macro activate_capture_visuals
    mov x0, x19
    mov x1, x27
    add x8, sp, #872
    ldp x3, x2, [x8]
    .word 0xa7000077 // Prepare and activate only the private hierarchy
    cbz w0, capture_destroy_camera
.endm
#endif
.p2align 2
#ifdef HK_MAP_CAPTURE_PACED
capture_drain:
    adr x8, sample_position
    movz x9, #0x35c8 // Queue starts at main + 0x2656dc8, relative to sample_position
    movk x9, #0xf4, lsl #16
    add x8, x8, x9
    ldr w9, [x8]
    cbz w9, capture_empty_queue
#ifdef HK_MAP_CAPTURE_CACHE
    ldr x1, [sp] // HeroController from the position trampoline
#endif
    mov x0, xzr
    b capture_region
capture_empty_queue:
    ret
#endif
capture_region:
    sub sp, sp, #992
    add x8, sp, #896
    stp x19, x20, [x8]
    stp x21, x22, [x8, #16]
    stp x23, x24, [x8, #32]
    stp x25, x26, [x8, #48]
    stp x27, x28, [x8, #64]
    stp x29, x30, [x8, #80]
    mov w25, w1
#ifdef HK_MAP_CAPTURE_LOOKUP
    mov x26, x0
    adr x0, capture_entered
    mov x1, #20
    .word 0xa7000054 // Debug output before any game-object lookup
    mov x0, x26
#endif
    adr x28, sample_position
    movz x8, #0x3800
    movk x8, #0x171, lsl #16
    sub x28, x28, x8

#ifdef HK_MAP_CAPTURE_PACED
    movz x8, #0x6dc8
    movk x8, #0x265, lsl #16
    add x8, x28, x8
    cbnz x0, capture_queue_empty
    mov x19, x8
#ifdef HK_MAP_CAPTURE_CACHE
    mov x0, x1
    bl capture_revision
    ldr x8, [x19, #16]
    cmp x9, x8
    b.ne capture_finish_queue
#endif
    ldr w0, [x19]
    .word 0xa7000059 // IL2CPP GC handle: get target
    cbz x0, capture_finish_queue
    ldr x23, [x0, #24]
    ldp w25, w27, [x19, #4] // Original capture frame and next byte offset
    add x26, x0, #32
    add x26, x26, x27
#ifdef HK_MAP_CAPTURE_COMPASS
    // Mirror this frame's eight log chunks in one loopback datagram. Eden
    // stops writing the disk log at 100 MiB and logcat truncates the burst.
    // Copy only valid PNG bytes. Keep the managed array and log path intact.
    subs w9, w23, w27
    b.ls capture_finish_queue
    mov w10, #3072
    cmp w9, w10
    csel w9, w9, w10, lo
    sub sp, sp, #3104
    movz w8, #0x4d48
    movk w8, #0x3250, lsl #16 // HMP2
    stp w8, w25, [sp]
    stp w27, w23, [sp, #8]
    ldr x8, [x19, #16] // Revision, save generation, area slot
    str x8, [sp, #16]
    add x2, x9, #24
    mov x10, x26
    add x11, sp, #24
capture_copy_packet:
    ldrb w8, [x10], #1
    strb w8, [x11], #1
    subs w9, w9, #1
    b.ne capture_copy_packet
    mov x0, x28
    mov x1, sp
    mov w3, #1 // Reuse the open position socket without polling for requests.
    .word 0xa700008a // publish_position
    add sp, sp, #3104
    mov w8, #8
    str w8, [sp, #32] // Bound transfer work per game frame.
#endif
    b capture_chunk
capture_queue_empty:
    ldr w8, [x8]
    cbnz w8, capture_return
#endif
#if defined(HK_MAP_CAPTURE_CACHE) && defined(HK_MAP_CAPTURE_PACED)
    bl capture_revision
    cbz x9, capture_return
    mov x19, x10
#ifdef HK_MAP_CAPTURE_COMPASS
    ldr w8, [x19, #0x1c] // GameManager.gameState
    sub w8, w8, #3 // EnteringLevel or Playing
    cmp w8, #1
    b.hi capture_return
#endif
#else
    ldr x19, [x0, #0x448] // HeroController.gm
    cbz x19, capture_return
#ifdef HK_MAP_HIDDEN_CAPTURE
    ldr x9, [x19, #0xb8] // GameManager.sm
    cbz x9, capture_return
    ldr w9, [x9, #0x1c] // SceneManager.mapZone
    cmp w9, #19 // Abyss
    ccmp w9, #29, #4, ne // Lower Tram
    b.ne capture_return
    ldr x8, [x0, #0x480] // HeroController.playerData
    cbz x8, capture_return
    ldrb w9, [x8, #0xb10] // PlayerData.mapAbyss
    cbz w9, capture_return
    ldr x9, [x8, #0xac8] // PlayerData.scenesMapped
    cbz x9, capture_return
    ldr w8, [x8, #0x18] // PlayerData.profileID
    ldr w9, [x9, #0x1c] // List<string>._version
    orr x9, x9, x8, lsl #32
#endif
#endif
#ifdef HK_MAP_CAPTURE_CACHE
    str x9, [sp, #888]
#ifdef HK_MAP_CAPTURE_COMPASS
    lsr x11, x9, #56
    movz x8, #(HK_MAP_COMPLETED_REVISIONS - 8) & 0xffff
    movk x8, #HK_MAP_COMPLETED_REVISIONS >> 16, lsl #16
    add x8, x28, x8
    ldr x8, [x8, x11, lsl #3]
#else
    movz x8, #0x6dc0
    movk x8, #0x265, lsl #16
    ldr x8, [x28, x8] // Unused end of the module's writable alignment page
#endif
    cmp x9, x8
    b.eq capture_return
#ifdef HK_MAP_CAPTURE_COMPASS
    movz x8, #(HK_MAP_RETRY_FRAME - 4) & 0xffff
    movk x8, #HK_MAP_RETRY_FRAME >> 16, lsl #16
    add x8, x28, x8
    ldr w10, [x8, x11, lsl #2]
    cmp w25, w10
    b.lo capture_return
    add w10, w25, #32
    str w10, [x8, x11, lsl #2]
#endif
#endif
    ldr x23, [x19, #0x98] // GameManager.gameMap
    cbz x23, capture_return
    ldr x8, [x23, #16] // Unity object native pointer
    cbz x8, capture_return
    movz x8, #0x7f50
    movk x8, #0x256, lsl #16
    ldr x1, [x28, x8] // MethodInfo for GameObject.GetComponent<GameMap>()
    cbz x1, capture_return
    mov x0, x23
    .word 0xa7000020
    cbz x0, capture_return
#ifdef HK_MAP_CAPTURE_COMPASS
    str x0, [sp, #880] // GameMap component for the capture's camera calibration
#else
#ifdef HK_MAP_HIDDEN_CAPTURE
    mov x26, x0 // Original GameMap component
#endif
    ldr x0, [x0, #0x80] // GameMap.areaAncientBasin
    cbz x0, capture_return
    ldr x8, [x0, #16]
    cbz x8, capture_return
#ifdef HK_MAP_HIDDEN_CAPTURE
    mov x27, x0 // Original region root
    mov x0, x26
    mov x1, xzr
    .word 0xa7000040 // System.Object.GetType
    cbz x0, capture_return
    mov x1, xzr
    .word 0xa7000041 // System.MonoType.get_BaseType
    cbz x0, capture_return
#ifdef HK_MAP_CAPTURE_VISUALS
    str x0, [sp, #880] // Keep the MonoBehaviour type for the private clone
#else
    mov x1, x0 // MonoBehaviour
    mov x0, x27
    mov w2, #1 // Include inactive objects
    mov x3, xzr
    .word 0xa7000042 // GameObject.GetComponentsInChildren(Type, bool)
    cbz x0, capture_return
    ldr x8, [x0, #24]
    cbnz x8, capture_return
#endif
#else
    mov x1, xzr
    .word 0xa7000021 // GameObject.get_activeInHierarchy
    tbz w0, #0, capture_return
#endif
#endif

    ldr x8, [x19, #0x70] // GameManager.gameCams
    cbz x8, capture_return
    ldr x21, [x8, #0x18] // GameCameras.hudCamera
    cbz x21, capture_return
    ldr x8, [x21, #16]
    cbz x8, capture_return
    movz x8, #0x6b68
    movk x8, #0x242, lsl #16
    ldr x8, [x28, x8] // Texture2D class reference relocation
    cbz x8, capture_return
    ldr x24, [x8]
    cbz x24, capture_return

#ifndef HK_MAP_CAPTURE_COMPASS
    adr x0, capture_started
    mov x1, #19
    .word 0xa7000022 // Debug output
#endif
#ifndef HK_MAP_CAPTURE_LOOKUP
#ifdef HK_MAP_CAPTURE_COMPASS
    mov x0, x28
    ldr x1, [sp, #880] // GameMap
    ldr x2, [sp, #888] // Map revision with region ID
    mov x3, x23 // Original GameObject supplies the managed class
    mov x4, x21 // Original HUD camera supplies the managed class
    .word 0xa7000081 // Prepare a framed, isolated copy of the region
    cbz x1, capture_return
    mov x19, x0 // Private inactive root and its cloned area
    mov x22, x1 // Separate off-screen camera
#else
    ldr x0, [x23] // Existing GameObject's managed class
    .word 0xa7000023 // il2cpp object_new
    cbz x0, capture_return
    mov x19, x0
    mov x1, xzr
    .word 0xa7000024 // GameObject default constructor
#ifdef HK_MAP_HIDDEN_CAPTURE
    mov x0, x19
    mov w1, wzr
    mov x2, xzr
    .word 0xa7000043 // Keep the private hierarchy inactive during preparation
    mov x0, x26
    mov x1, xzr
    .word 0xa7000044 // System.Object.GetType (GameMap)
    cbz x0, capture_destroy_camera
    mov x1, x0
    mov x0, x19
    mov x2, xzr
    .word 0xa7000045 // Add private GameMap component to the inactive root
    cbz x0, capture_destroy_camera
    mov x20, x0
    ldr x8, [x26, #0x20] // GameMap.pd
    str x8, [x20, #0x20]
    mov x0, x19
    mov x1, xzr
    .word 0xa7000046 // GameObject.get_transform
    mov x2, x0
    mov x0, xzr
    mov x1, x27
    mov w3, #1 // Preserve the original world transform
    mov x4, xzr
    .word 0xa7000047 // Object.Instantiate(Object, Transform, bool)
    mov x27, x0
    cbz x27, capture_destroy_camera
    mov x0, x20
    mov w1, wzr // Apply rooms as well as pins to the private copy
    mov x2, xzr
    .word 0xa7000048 // GameMap.SetupMap
#ifdef HK_MAP_CAPTURE_VISUALS
    str x20, [sp, #872] // Private GameMap for the copied area display components
#else
    mov x0, xzr
    mov x1, x20
    mov x2, xzr
    .word 0xa7000049 // Remove the inactive GameMap before enabling any object
#endif
    mov x0, x19
    mov x1, xzr
    .word 0xa700004a // GameObject.get_transform
    mov x1, xzr
    .word 0xa700004b // System.Object.GetType (Transform)
    cbz x0, capture_destroy_camera
    mov x1, x0
    mov x0, x27
    mov w2, #1
    mov x3, xzr
    .word 0xa700004c // GameObject.GetComponentsInChildren(Type, bool)
    cbz x0, capture_destroy_camera
    mov x20, x0
    ldr x8, [x20, #24]
    cmp x8, #512
    b.hi capture_destroy_camera
    mov x22, xzr
capture_layer_loop:
    ldr x8, [x20, #24]
    cmp x22, x8
    b.hs capture_activate_region
    add x8, x20, #32
    ldr x0, [x8, x22, lsl #3]
    add x22, x22, #1
    mov x1, xzr
    .word 0xa700004d // Component.get_gameObject
#ifdef HK_MAP_CAPTURE_LAYER30
    mov w1, #30 // Unity reserves layer 31 for Editor previews
#else
    mov w1, #31
#endif
    mov x2, xzr
    .word 0xa700004e // Move only the copied GameObject onto the capture layer
    b capture_layer_loop
capture_activate_region:
    mov x0, x27
    mov w1, #1
    mov x2, xzr
    .word 0xa700004f // SetActive on the copied region
#endif
#ifdef HK_MAP_CAPTURE_ACTIVE_CAMERA
    // Match the camera construction order from the native HUD capture.
    activate_capture_visuals
#endif
    mov x0, x21
    mov x1, xzr
    .word 0xa7000025 // System.Object.GetType
    cbz x0, capture_destroy_camera
    mov x1, x0
    mov x0, x19
    mov x2, xzr
    .word 0xa7000026 // GameObject.AddComponent(Type)
    cbz x0, capture_destroy_camera
    mov x22, x0

#ifdef HK_MAP_CAPTURE_TRACE
    adr x0, capture_camera_ready
    mov x1, #capture_camera_ready_len
    .word 0xa7000055 // Private camera created
    mov x0, x22
#endif
    mov x1, x21
    mov x2, xzr
    .word 0xa7000027 // Camera.CopyFrom
    mov x0, x22
    mov x1, xzr
    mov x2, xzr
    .word 0xa7000028 // Behaviour.set_enabled(false)
#ifdef HK_MAP_HIDDEN_CAPTURE
    mov x0, x22
#ifdef HK_MAP_CAPTURE_WIDE_MASK
    mov w1, #-1
#elif defined(HK_MAP_CAPTURE_LAYER30)
    mov w1, #0x40000000
#else
    mov w1, #0x80000000
#endif
    mov x2, xzr
    .word 0xa7000050 // Camera.set_cullingMask
#endif
    mov x0, x21
    mov x1, sp
    mov x2, xzr
    .word 0xa7000029 // Camera.INTERNAL_get_worldToCameraMatrix
    mov x0, x22
    mov x1, sp
    mov x2, xzr
    .word 0xa700002a // Camera.INTERNAL_set_worldToCameraMatrix
    mov x0, x21
    mov x1, sp
    mov x2, xzr
    .word 0xa700002b // Camera.INTERNAL_get_projectionMatrix
    mov x0, x22
    mov x1, sp
    mov x2, xzr
    .word 0xa700002c // Camera.INTERNAL_set_projectionMatrix

    mov x0, x22
    mov w1, #2 // CameraClearFlags.SolidColor
    mov x2, xzr
    .word 0xa700002d // Camera.set_clearFlags
    stp xzr, xzr, [sp]
    mov x0, x22
    mov x1, sp
    mov x2, xzr
    .word 0xa700002e // Camera.INTERNAL_set_backgroundColor

#if defined(HK_MAP_CAPTURE_VISUALS) && !defined(HK_MAP_CAPTURE_ACTIVE_CAMERA)
    activate_capture_visuals
#endif
#endif
    mov x0, xzr
    mov w1, #HK_MAP_CAPTURE_WIDTH
    mov w2, #HK_MAP_CAPTURE_HEIGHT
    mov w3, #24
    mov x4, xzr
    .word 0xa700002f // RenderTexture.GetTemporary
    cbz x0, capture_destroy_camera
    mov x20, x0
    mov x0, x24
    .word 0xa7000030 // il2cpp object_new
    mov x24, x0
    cbz x24, capture_release_target
    mov w1, #HK_MAP_CAPTURE_WIDTH
    mov w2, #HK_MAP_CAPTURE_HEIGHT
    mov w3, #4 // TextureFormat.RGBA32
    mov w4, wzr // No mip maps
    mov x5, xzr
    .word 0xa7000031 // Texture2D constructor

    mov x0, x22
    mov x1, x20
    mov x2, xzr
    .word 0xa7000032 // Camera.set_targetTexture
#if defined(HK_MAP_HIDDEN_CAPTURE) && !defined(HK_MAP_CAPTURE_VISUALS)
    mov x0, x19
    mov w1, #1
    mov x2, xzr
    .word 0xa7000051 // Enable the private hierarchy only for the off-screen render
#endif
    .word 0xa7000033 // RenderTexture::get_active native binding
    mov x21, x0
#ifdef HK_MAP_CAPTURE_TRACE
    adr x0, capture_render_started
    mov x1, #capture_render_started_len
    .word 0xa7000056 // Camera target and CPU texture ready
#endif
    mov x0, x22
    mov x1, xzr
    .word 0xa7000034 // Camera.Render
#ifdef HK_MAP_CAPTURE_TRACE
    adr x0, capture_render_finished
    mov x1, #capture_render_finished_len
    .word 0xa7000057 // Camera.Render returned
#endif
    mov x0, x20
    .word 0xa7000035 // RenderTexture::set_active native binding
    stp xzr, xzr, [sp]
    adr x8, capture_dimensions
    ldr x8, [x8]
    str x8, [sp, #8]
    mov x0, x24
    mov x1, sp
    mov w2, wzr
    mov w3, wzr
    mov w4, wzr
    .word 0xa7000036 // Texture2D::INTERNAL_CALL_ReadPixels
    mov x0, x21
    .word 0xa7000037 // RenderTexture::set_active native binding
    mov x0, x22
    mov x1, xzr
    mov x2, xzr
    .word 0xa7000038 // Camera.set_targetTexture(null)
    mov x0, x24
    mov x1, xzr
    .word 0xa7000039 // Texture2D.EncodeToPNG
    mov x26, x0
#if defined(HK_MAP_CAPTURE_TRACE) || defined(HK_MAP_CAPTURE_VISUALS)
    adr x0, capture_readback_finished
    mov x1, #capture_readback_finished_len
    .word 0xa7000058 // ReadPixels and EncodeToPNG returned
#endif
    mov x0, xzr
    mov x1, x24
    mov x2, xzr
    .word 0xa700003a // Object.Destroy(Texture2D)
    cbz x26, capture_release_target
    ldr x23, [x26, #24] // Il2CppArray.max_length
    cmp x23, #8
    b.lo capture_release_target
    cmp x23, #256, lsl #12
    b.hi capture_release_target
    ldr x8, [x26, #32]
    adr x9, capture_signature
    ldr x9, [x9]
    cmp x8, x9
    b.ne capture_release_target
#ifdef HK_MAP_CAPTURE_PACED
    mov x0, x26
    mov w1, wzr
    mov w2, #2 // GCHandleType.Normal keeps the encoded byte[] live in the managed heap
    .word 0xa700005a // IL2CPP GC handle: allocate
    cbz w0, capture_release_target
    movz x8, #0x6dc8
    movk x8, #0x265, lsl #16
    add x8, x28, x8
    stp w0, w25, [x8]
    str wzr, [x8, #8]
#ifdef HK_MAP_CAPTURE_CACHE
    ldr x9, [sp, #888]
    str x9, [x8, #16] // Cache the revision only after the final chunk is sent
#endif
    b capture_release_target
#else
    add x26, x26, #32
    mov w27, wzr
#endif
capture_chunk:
    adr x10, capture_prefix
    ldr x8, [x10]
    ldr w9, [x10, #8]
    ldrb w10, [x10, #12]
    str x8, [sp, #64]
    str w9, [sp, #72]
    strb w10, [sp, #76]
    add x12, sp, #77
    adr x13, digits
    mov w14, w25
    bl capture_hexword
    mov w14, w27
    bl capture_hexword
    mov w14, w23
    bl capture_hexword
    sub w16, w23, w27
    mov w8, #384
    cmp w16, w8
    csel w16, w16, w8, lo
    add w27, w27, w16
capture_hexbyte:
    ldrb w8, [x26], #1
    lsr w9, w8, #4
    and w8, w8, #15
    ldrb w9, [x13, x9]
    ldrb w8, [x13, x8]
    strb w9, [x12], #1
    strb w8, [x12], #1
    subs w16, w16, #1
    b.ne capture_hexbyte
    mov w8, #10
    strb w8, [x12], #1
    add x0, sp, #64
    sub x1, x12, x0
    .word 0xa700003b // Debug output
    cmp w27, w23
#ifdef HK_MAP_CAPTURE_PACED
#ifdef HK_MAP_CAPTURE_CACHE
    b.lo capture_advance_queue
    ldr x8, [x19, #16]
#ifdef HK_MAP_CAPTURE_COMPASS
    lsr x9, x8, #56
    movz x10, #(HK_MAP_COMPLETED_REVISIONS - 8) & 0xffff
    movk x10, #HK_MAP_COMPLETED_REVISIONS >> 16, lsl #16
    add x10, x28, x10
    str x8, [x10, x9, lsl #3]
    // Eden buffers the last part of the PNG in its disk log until another block arrives.
    sub sp, sp, #4096
    mov x8, #0x2020202020202020
    mov x9, sp
    mov w10, #256
capture_flush_block:
    stp x8, x8, [x9], #16
    subs w10, w10, #1
    b.ne capture_flush_block
    mov w8, #10
    sturb w8, [x9, #-1]
    mov x0, sp
    mov x1, #4096
    .word 0xa7000083 // Flush the final PNG bytes without changing Eden's log settings.
    add sp, sp, #4096
#else
    stur x8, [x19, #-8]
#endif
    b capture_finish_queue
capture_advance_queue:
#ifdef HK_MAP_CAPTURE_COMPASS
    ldr w8, [sp, #32]
    subs w8, w8, #1
    str w8, [sp, #32]
    b.ne capture_chunk
#endif
#else
    b.hs capture_finish_queue
#endif
    str w27, [x19, #8]
    b capture_return
capture_finish_queue:
    ldr w0, [x19]
    str wzr, [x19]
    .word 0xa700005b // IL2CPP GC handle: free
    b capture_return
#else
    b.lo capture_chunk
#ifdef HK_MAP_HIDDEN_CAPTURE
    movz x8, #0x6dc0
    movk x8, #0x265, lsl #16
    ldr x9, [sp, #888]
    str x9, [x28, x8] // Remember this save slot and mapped-list revision
#endif
#endif

capture_release_target:
    mov x0, xzr
    mov x1, x20
    mov x2, xzr
    .word 0xa700003c // RenderTexture.ReleaseTemporary
capture_destroy_camera:
#if defined(HK_MAP_HIDDEN_CAPTURE) || defined(HK_MAP_CAPTURE_COMPASS)
    mov x0, x19
    mov w1, wzr
    mov x2, xzr
    .word 0xa7000052 // Remove the temporary hierarchy from the game frame
#endif
    mov x0, xzr
    mov x1, x19
    mov x2, xzr
    .word 0xa700003d // Object.Destroy(GameObject)
#endif
capture_return:
    add x8, sp, #896
    ldp x19, x20, [x8]
    ldp x21, x22, [x8, #16]
    ldp x23, x24, [x8, #32]
    ldp x25, x26, [x8, #48]
    ldp x27, x28, [x8, #64]
    ldp x29, x30, [x8, #80]
    add sp, sp, #992
    ret

#if defined(HK_MAP_CAPTURE_CACHE) && defined(HK_MAP_CAPTURE_PACED)
// Return the current owned map revision and GameManager, or zero if out of scope.
capture_revision:
    ldr x10, [x0, #0x448] // HeroController.gm
    cbz x10, capture_no_revision
#ifdef HK_MAP_CAPTURE_COMPASS
    movz x12, #HK_MAP_ACTIVE & 0xffff
    movk x12, #HK_MAP_ACTIVE >> 16, lsl #16
    add x12, x28, x12
    ldr x8, [x12] // Scene used to resolve this slot.
    ldr x9, [x10, #0x28] // GameManager.sceneName
    cmp x8, x9
    b.ne capture_no_revision
    ldp w11, w9, [x12, #HK_MAP_ACTIVE_SLOT]
    cbz w11, capture_no_revision
#else
    ldr x9, [x10, #0xb8] // GameManager.sm
    cbz x9, capture_no_revision
    ldr w9, [x9, #0x1c] // SceneManager.mapZone
    cmp w9, #19 // Abyss
    ccmp w9, #29, #4, ne // Lower Tram
    b.ne capture_no_revision
#endif
    ldr x8, [x0, #0x480] // HeroController.playerData
    cbz x8, capture_no_revision
#ifndef HK_MAP_CAPTURE_COMPASS
    ldrb w9, [x8, #0xb10] // PlayerData.mapAbyss
#endif
    cbz w9, capture_no_revision
    ldr x9, [x8, #0xac8] // PlayerData.scenesMapped
    cbz x9, capture_no_revision
#ifdef HK_MAP_CAPTURE_COMPASS
    ldr w8, [x12, #HK_MAP_SAVE_EPOCH - HK_MAP_ACTIVE]
#else
    ldr w8, [x8, #0x18] // PlayerData.profileID
#endif
    ldr w9, [x9, #0x1c] // List<string>._version
    orr x9, x9, x8, lsl #32
#ifdef HK_MAP_CAPTURE_COMPASS
    ldr w8, [x12, #HK_MAP_PREFETCH - HK_MAP_ACTIVE]
    cmp w8, #0
    csel w11, w8, w11, ne
    orr x9, x9, x11, lsl #56
#endif
    ret
capture_no_revision:
    mov x9, xzr
    ret
#endif

#ifdef HK_MAP_CAPTURE_LOOKUP
capture_entered:
    .ascii "\nHKMAP-CAP/1 lookup\n"
#endif

#ifndef HK_MAP_CAPTURE_LOOKUP
#include "capture-hex.inc"
#endif

#if defined(HK_MAP_CAPTURE_FEED) && !defined(HK_MAP_CAPTURE_PROJECT)
#include "capture-state.inc"
#endif

.p2align 3
capture_dimensions:
    .float HK_MAP_CAPTURE_WIDTH, HK_MAP_CAPTURE_HEIGHT
capture_signature:
    .byte 137, 80, 78, 71, 13, 10, 26, 10
capture_prefix:
    .ascii "\nHKMAP-PNG/1 "
#ifndef HK_MAP_CAPTURE_COMPASS
capture_started:
    .ascii "\nHKMAP-CAP/1 start\n"
#endif
#ifdef HK_MAP_CAPTURE_TRACE
capture_camera_ready:
    .ascii "\nHKMAP-CAP/1 camera\n"
.equ capture_camera_ready_len, . - capture_camera_ready
capture_render_started:
    .ascii "\nHKMAP-CAP/1 render\n"
.equ capture_render_started_len, . - capture_render_started
capture_render_finished:
    .ascii "\nHKMAP-CAP/1 rendered\n"
.equ capture_render_finished_len, . - capture_render_finished
#endif
#if defined(HK_MAP_CAPTURE_TRACE) || defined(HK_MAP_CAPTURE_VISUALS)
capture_readback_finished:
    .ascii "\nHKMAP-CAP/1 encoded\n"
.equ capture_readback_finished_len, . - capture_readback_finished
#endif
