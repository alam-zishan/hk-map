// Draw the game's own area artwork without opening the quick map.
#include <stdbool.h>
#include <stdint.h>
#include "capture-region.h"

typedef void *Object;
typedef struct { float x, y, z; } Vector3;
typedef struct { float r, g, b, a; } Color;
typedef struct { Vector3 center, extents; } Bounds;
typedef struct { Object root, camera; } CaptureObjects;
typedef struct { float left, bottom, near, right, top; } Frame;
typedef struct {
    uintptr_t header[3];
    uintptr_t count;
    Object items[];
} Array;

static Object field(Object object, unsigned offset) {
    return *(Object *)((uintptr_t)object + offset);
}

static bool live(Object object) {
    return object && field(object, 0x10);
}

static void fit_bounds(Frame *frame, Bounds bounds) {
    if (!(bounds.extents.x > 0 && bounds.extents.y > 0)) {
        return;
    }
    if (frame->left == frame->right) {
        frame->left = frame->right = bounds.center.x;
        frame->bottom = frame->top = bounds.center.y;
        frame->near = bounds.center.z;
    }
    frame->left = __builtin_fminf(frame->left, bounds.center.x - bounds.extents.x);
    frame->right = __builtin_fmaxf(frame->right, bounds.center.x + bounds.extents.x);
    frame->bottom = __builtin_fminf(frame->bottom, bounds.center.y - bounds.extents.y);
    frame->top = __builtin_fmaxf(frame->top, bounds.center.y + bounds.extents.y);
    frame->near = __builtin_fminf(frame->near, bounds.center.z - bounds.extents.z);
}

// Keep only the same visual scripts as the private Basin experiment.
// Store the names with the instructions so the add-on needs no runtime relocations.
static unsigned visual_kind(uintptr_t main, const char *name) {
    int (*const compare)(const char *, const char *) = (void *)(main + 0x309e800);
    const char *names;
    __asm__("adr %0, 1f\n"
            "b 2f\n"
            "1: .asciz \"TextContainer\", \"TextMeshPro\", \"RoughMapRoom\", \"GrubPin\", "
            "\"DisplayOnWorldMapOnly\", \"MapNextAreaDisplay\", \"SetTextMeshProGameText\", \"ChangeFontByLanguage\"\n"
            ".p2align 2\n"
            "2:" : "=r"(names));
    for (unsigned kind = 1; kind <= 8; ++kind) {
        if (compare(name, names) == 0) {
            return kind;
        }
        while (*names++) {}
    }
    return 0;
}

CaptureObjects prepare_region(uintptr_t main, Object map, uint64_t revision, Object source, Object hud) {
    Object (*const allocate)(Object) = (void *)(main + 0x51d84);
    void (*const construct)(Object, Object) = (void *)(main + 0x6f2110);
    Object (*const get_type)(Object, Object) = (void *)(main + 0x6c77fc);
    Object (*const base_type)(Object, Object) = (void *)(main + 0x68a394);
    Object (*const add_component)(Object, Object, Object) = (void *)(main + 0x6f230c);
    Object (*const object_transform)(Object, Object) = (void *)(main + 0x6f2a6c);
    Object (*const component_object)(Object, Object) = (void *)(main + 0xa5a64c);
    Object (*const instantiate)(Object, Object, Object, bool, Object) = (void *)(main + 0x8f32d8);
    Array *(*const descendants)(Object, Object, bool, Object) = (void *)(main + 0x6f2804);
    void (*const set_active)(Object, bool, Object) = (void *)(main + 0x6f2ba0);
    bool (*const active)(Object, Object) = (void *)(main + 0x6f2c70);
    void (*const set_layer)(Object, unsigned, Object) = (void *)(main + 0x6f2b34);
    void (*const set_parent)(Object, Object, bool, Object) = (void *)(main + 0x9ed028);
    void (*const set_position)(Object, Vector3, Object) = (void *)(main + 0x9ec110);
    void (*const destroy)(Object, Object, Object) = (void *)(main + 0x8f2080);
    void (*const strip)(Object, Object, Object) = (void *)(main + 0x8f219c);
    void (*const setup_map)(Object, bool, Object) = (void *)(main + 0x7c0228);
    void (*const behaviour_enabled)(Object, bool, Object) = (void *)(main + 0xa53e80);
    Object (*const get_component)(Object, Object) = (void *)(main + 0x9926bc);
    Object (*const sprite)(Object, Object) = (void *)(main + 0x9db794);
    Bounds (*const get_bounds)(Object, Object) = (void *)(main + 0x903098);
    bool (*const renderer_visible)(Object, Object) = (void *)(main + 0x902bb0);
    void (*const renderer_enabled)(Object, bool, Object) = (void *)(main + 0x902c14);
    Color (*const get_color)(Object, Object) = (void *)(main + 0x9db934);
    void (*const set_color)(Object, Color, Object) = (void *)(main + 0x9dba18);
    void (*const set_font)(Object, Object) = (void *)(main + 0x88e1c0);
    void (*const set_text)(Object, Object) = (void *)(main + 0x9734f8);
    Object (*const text_renderer)(Object, Object) = (void *)(main + 0x26d0e4);
    void (*const update_text_mesh)(Object, Object) = (void *)(main + 0x26dc00);

    const unsigned area_field = 0x78 + 8 * (unsigned)(revision >> 56);
    Object area = field(map, area_field);
    Object player = field(map, 0x20);
    Object *sprite_slot = *(Object **)(main + 0x2431858);
    if (!live(area) || !player || !sprite_slot || !*sprite_slot) {
        return (CaptureObjects){0, 0};
    }
    Object root = allocate(field(source, 0));
    if (!root) {
        return (CaptureObjects){0, 0};
    }
    construct(root, 0);
    set_active(root, false, 0);
    Object root_transform = object_transform(root, 0);
    Object map_type = get_type(map, 0);
    Object private_map = add_component(root, map_type, 0);
    Object copy = instantiate(0, area, root_transform, false, 0);
    if (!live(private_map) || !live(copy)) {
        goto failed;
    }
    *(Object *)((uintptr_t)private_map + 0x20) = player;
    *(Object *)((uintptr_t)private_map + area_field) = copy;
    *(bool *)((uintptr_t)private_map + 0x111) = true; // Show quick-map area links.
    behaviour_enabled(private_map, false, 0);
    setup_map(private_map, false, 0);

    Array *scripts = descendants(copy, base_type(map_type, 0), true, 0);
    if (!scripts || scripts->count > 256) {
        goto failed;
    }
    uint8_t kinds[256];
    for (uintptr_t index = 0; index < scripts->count; ++index) {
        Object script = scripts->items[index];
        unsigned kind = live(script) ? visual_kind(main, field(field(script, 0), 16)) : 0;
        kinds[index] = (uint8_t)kind;
        if (kind == 5 || kind == 6) {
            *(Object *)((uintptr_t)script + 0x18) = private_map;
        } else if (script && kind == 0) {
            strip(0, script, 0);
        }
    }
    Array *transforms = descendants(copy, get_type(root_transform, 0), true, 0);
    if (!transforms || transforms->count > 512) {
        goto failed;
    }
    for (uintptr_t index = 0; index < transforms->count; ++index) {
        set_layer(component_object(transforms->items[index], 0), 30, 0);
    }
    set_active(copy, true, 0);
    set_active(root, true, 0);
    for (uintptr_t index = 0; index < scripts->count; ++index) {
        if (kinds[index] == 7) {
            set_text(scripts->items[index], 0);
        } else if (kinds[index] == 8) {
            set_font(scripts->items[index], 0);
        }
    }

    Frame frame = {0};
    for (uintptr_t index = 0; index < transforms->count; ++index) {
        Object object = component_object(transforms->items[index], 0);
        Object renderer = active(object, 0) ? get_component(object, *sprite_slot) : 0;
        if (!live(renderer) || !live(sprite(renderer, 0))) {
            continue;
        }
        // The stock map fade can leave a cloned sprite fully transparent.
        Color color = get_color(renderer, 0);
        if (color.a == 0) {
            color.a = 1;
            set_color(renderer, color, 0);
        }
        renderer_enabled(renderer, true, 0);
        fit_bounds(&frame, get_bounds(renderer, 0));
    }
    if (!(frame.left < frame.right && frame.bottom < frame.top)) {
        goto failed;
    }
    for (uintptr_t index = 0; index < scripts->count; ++index) {
        Object text = scripts->items[index];
        if (kinds[index] != 2 || !active(component_object(text, 0), 0)) {
            continue;
        }
        Object renderer = text_renderer(text, 0);
        if (live(renderer) && renderer_visible(renderer, 0)) {
            update_text_mesh(text, 0);
            fit_bounds(&frame, get_bounds(renderer, 0));
        }
    }
    Object camera_object = allocate(field(source, 0));
    if (!camera_object) {
        goto failed;
    }
    construct(camera_object, 0);
    Object camera_transform = object_transform(camera_object, 0);
    set_parent(camera_transform, root_transform, false, 0);
    Object camera = add_component(camera_object, get_type(hud, 0), 0);
    if (!live(camera)) {
        goto failed;
    }
    behaviour_enabled(camera, false, 0);
    float aspect; // 16:9, without a literal pool outside the patch.
    __asm__("movz w8, #0x8e39\nmovk w8, #0x3fe3, lsl #16\nfmov %s0, w8" : "=w"(aspect) : : "w8");
    float half_height = __builtin_fmaxf((frame.top - frame.bottom) * 0.5f,
                                       (frame.right - frame.left) * 0.28125f);
    set_position(camera_transform, (Vector3){(frame.left + frame.right) * 0.5f,
                                            (frame.bottom + frame.top) * 0.5f, frame.near - 10}, 0);
    ((void (*)(Object, bool, Object))(main + 0xa55368))(camera, true, 0);
    ((void (*)(Object, float, Object))(main + 0xa55574))(camera, aspect, 0);
    ((void (*)(Object, float, Object))(main + 0xa55298))(camera, half_height * 1.125f, 0);
    ((void (*)(Object, unsigned, Object))(main + 0xa55644))(camera, 1u << 30, 0);
    ((void (*)(Object, unsigned, Object))(main + 0xa561fc))(camera, 2, 0);
    Color transparent = {0, 0, 0, 0};
    ((void (*)(Object, Color *, Object))(main + 0xa55870))(camera, &transparent, 0);
    ((void (*)(uintptr_t, Object, Object, uint64_t))(main + 0x30f68c0))(
        main, camera, object_transform(copy, 0), revision);
    // Send the calibrated bounds of the PNG independently of the active room.
    Vector3 (*const local_position)(Object, Object) = (void *)(main + 0x9ec1f8);
    Vector3 origin = local_position(object_transform(area, 0), 0);
    float *placement = (float *)(main + HK_MAP_PREFETCH + 4);
    __builtin_memcpy(placement, (void *)(main + HK_MAP_PROJECTION + 16 * ((revision >> 56) - 1)), 16);
    placement[4] = origin.x;
    placement[5] = origin.y;
    return (CaptureObjects){root, camera};

failed:
    set_active(root, false, 0);
    destroy(0, root, 0);
    return (CaptureObjects){0, 0};
}

// Fill the atlas in the background, with the live area's capture taking priority.
// Map field order for 1.3.2.9, indexed by the native GameMap field at 0x80 + i*8.
void select_tile(uintptr_t main, Object hero) {
    unsigned *tile = (unsigned *)(main + HK_MAP_PREFETCH);
    *tile = 0;
    unsigned slot = *(unsigned *)(main + HK_MAP_ACTIVE + HK_MAP_ACTIVE_SLOT);
    Object player = field(hero, 0x480);
    if (!slot || !player) return;
    Object mapped = field(player, 0xac8);
    if (!mapped) return;
    uint64_t key = *(unsigned *)((uintptr_t)mapped + 0x1c)
                    | (uint64_t)*(unsigned *)(main + HK_MAP_SAVE_EPOCH) << 32;
    uint64_t *done = (uint64_t *)(main + HK_MAP_COMPLETED_REVISIONS);
    if (done[slot-1] != (key | (uint64_t)slot << 56)) return;
    const uint8_t *flags;
    __asm__("adr %0, 1f\nb 2f\n"
            "1: .byte 13,6,10,1,8,9,3,5,2,11,4,12,0,7\n.p2align 2\n2:" : "=r"(flags));
    for (unsigned i = 0; i < HK_MAP_CACHE_SIZE; i++) {
        if (*(uint8_t *)((uintptr_t)player + 0xb03 + flags[i]) &&
            done[i] != (key | (uint64_t)(i+1) << 56)) {
            *tile = i+1;
            break;
        }
    }
}
