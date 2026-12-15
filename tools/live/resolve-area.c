// Read the game's live PlayMaker quick-map rules without entering its Open state.
#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>
#include "capture-region.h"

typedef void *Object;

typedef struct {
    uintptr_t header[3];
    uintptr_t count;
    Object items[];
} Array;

typedef struct {
    uintptr_t header[2];
    unsigned length;
    uint16_t characters[];
} String;

typedef struct {
    Object scene, door, map, ownership;
    unsigned offset, slot, owned, zone;
    char name[40];
} ActiveArea;

_Static_assert(sizeof(ActiveArea) == HK_MAP_SAVE_EPOCH - HK_MAP_ACTIVE,
               "Active selection must end before the cache slots");

_Static_assert(offsetof(ActiveArea, offset) == HK_MAP_ACTIVE_ROOT
                && offsetof(ActiveArea, slot) == HK_MAP_ACTIVE_SLOT
                && offsetof(ActiveArea, owned) == HK_MAP_ACTIVE_OWNED
                && offsetof(ActiveArea, zone) == HK_MAP_ACTIVE_ZONE
                && offsetof(ActiveArea, name) == HK_MAP_ACTIVE_NAME,
               "Active selection must match the assembly layout");

static Object field(Object object, unsigned offset) {
    return object ? *(Object *)((uintptr_t)object + offset) : 0;
}

static bool matches(const String *text, const char *literal) {
    if (!text) {
        return false;
    }
    for (unsigned index = 0; index < text->length; ++index) {
        if (!literal[index] || text->characters[index] != (unsigned char)literal[index]) {
            return false;
        }
    }
    return !literal[text->length];
}

static bool equal(const String *first, const String *second) {
    if (!first || !second || first->length != second->length) {
        return false;
    }
    for (unsigned index = 0; index < first->length; ++index) {
        if (first->characters[index] != second->characters[index]) {
            return false;
        }
    }
    return true;
}

// A native QuickMap method activates one field of GameMap. Match the
// SetActive(true) call within the area fields of this verified executable.
static unsigned root_offset(uintptr_t main, Object map, Object method_name) {
    Object (*const type)(Object, Object) = (void *)(main + 0x6c77fc);
    Object (*const method)(Object, Object, Object) = (void *)(main + 0x4cc364);
    Object reflection = method(type(map, 0), method_name, 0);
    const uint32_t *code = field(field(reflection, 0x10), 0);
    if (!code || (uintptr_t)code < main || (uintptr_t)code >= main + 0x1713800 - 0x154) {
        return 0;
    }
    for (unsigned index = 0; index + 3 < 0x154 / 4; ++index) {
        uint32_t load = code[index];
        uint32_t call = code[index + 3];
        unsigned offset = ((load >> 10) & 0xfff) * 8;
        int32_t displacement = (int32_t)(call << 6) >> 4;
        if ((load & 0xffc003ff) == 0xf9400260 && offset >= 0x80 && offset <= 0xe8
                && code[index + 1] == 0x320003e1 && code[index + 2] == 0xaa1f03e2
                && (call >> 26) == 0x25
                && (uintptr_t)(code + index + 3) + displacement == main + 0x6f2ba0) {
            return offset;
        }
    }
    return 0;
}

static Array *quick_map_states(uintptr_t main, const char *quick_map) {
    Object (*const all_fsms)(Object) = (void *)(main + 0xb1cff4);
    Object fsms = all_fsms(0);
    Array *items = field(fsms, 0x10);
    unsigned count = fsms ? *(unsigned *)((uintptr_t)fsms + 0x18) : 0;
    if (!items || count > items->count) {
        return 0;
    }
    for (unsigned index = 0; index < count; ++index) {
        Object fsm = field(items->items[index], 0x18);
        if (matches(field(fsm, 0x30), quick_map)) {
            return field(fsm, 0x40);
        }
    }
    return 0;
}

static Object select_state(Array *states, Object zone, const char *check_area) {
    if (!states) {
        return 0;
    }
    for (unsigned index = 0; index < states->count; ++index) {
        Object state = states->items[index];
        if (!matches(field(state, 0x30), check_area)) {
            continue;
        }
        Array *transitions = field(state, 0x58);
        for (unsigned rule = 0; transitions && rule < transitions->count; ++rule) {
            Object transition = transitions->items[rule];
            if (!equal(field(field(transition, 0x10), 0x10), zone)) {
                continue;
            }
            Object target = field(transition, 0x18);
            for (unsigned next = 0; next < states->count; ++next) {
                if (equal(field(states->items[next], 0x30), target)) {
                    return states->items[next];
                }
            }
        }
    }
    return 0;
}

static bool copy_title(ActiveArea *area, const String *title, unsigned start, bool split) {
    unsigned used = 0;
    if (!title || title->length <= start) {
        return false;
    }
    for (unsigned i = start; i < title->length && used < sizeof(area->name) - 3; ++i) {
        unsigned ch = title->characters[i];
        if (ch == ' ' || (split && i > start && ch >= 'A' && ch <= 'Z')) {
            area->name[used++] = '_';
        }
        if (ch == ' ') {
            continue;
        }
        if (!((ch >= 'A' && ch <= 'Z') || (ch >= 'a' && ch <= 'z') || (ch >= '0' && ch <= '9'))) {
            return false;
        }
        area->name[used++] = (char)ch;
    }
    area->name[used++] = ' ';
    area->name[used] = 0;
    return true;
}

void resolve_area(uintptr_t main, Object hero, unsigned frame) {
    const char *names;
    __asm__("adr %0, 1f\n"
            "b 2f\n"
            "1: .asciz \"Quick Map\", \"Check Area\", \"SendMessage\", \"PlayerDataBoolTest\", \"GetLanguageString\"\n"
            ".p2align 2\n"
            "2:" : "=r"(names));
    ActiveArea *area = (void *)(main + HK_MAP_ACTIVE);
    Object manager = field(hero, 0x448);
    Object original = field(manager, 0x98);
    Object scene = field(manager, 0x28);
    Object scene_manager = field(manager, 0xb8);
    Object map_getter = *(Object *)(main + 0x2567f50);
    unsigned state = manager ? *(unsigned *)((uintptr_t)manager + 0x1c) : 0;
    if (!scene_manager || !field(original, 0x10) || !map_getter || state < 3) {
        area->scene = 0;
        area->offset = area->slot = area->owned = 0;
        return;
    }
    Object (*const get_component)(Object, Object) = (void *)(main + 0x9926bc);
    Object map = get_component(original, map_getter);
    if (!field(map, 0x10)) {
        area->scene = 0;
        area->offset = area->slot = area->owned = 0;
        return;
    }
    Object door = *(bool *)((uintptr_t)map + 0x78) ? field(map, 0x60) : 0;
    unsigned zone = *(unsigned *)((uintptr_t)scene_manager + 0x1c);
    if (scene != area->scene || door != area->door || map != area->map || zone != area->zone
            || (!area->offset && frame % 64 == 0)) {
        area->scene = scene;
        area->door = door;
        area->map = map;
        area->zone = zone;
        area->offset = area->slot = 0;
        area->ownership = 0;
        Object (*const get_zone)(Object, Object) = (void *)(main + 0x7c31b8);
        Object effective = door ? door : get_zone(manager, 0);
        Array *states = quick_map_states(main, names);
        Array *actions = field(select_state(states, effective, names + 10), 0x60);
        Object method_name = 0;
        Object key = 0;
        Object sheet = 0;
        int (*const compare)(const char *, const char *) = (void *)(main + 0x309e800);
        for (unsigned i = 0; actions && i < actions->count; ++i) {
            Object action = actions->items[i];
            if (!action || !*(bool *)((uintptr_t)action + 0x18)) {
                continue;
            }
            const char *type_name = field(field(action, 0), 0x10);
            if (compare(type_name, names + 21) == 0) {
                method_name = field(field(action, 0x58), 0x10);
            } else if (compare(type_name, names + 33) == 0) {
                area->ownership = field(field(action, 0x50), 0x30);
            } else if (compare(type_name, names + 52) == 0) {
                sheet = field(field(action, 0x48), 0x30);
                key = field(field(action, 0x50), 0x30);
            }
        }
        if (method_name) {
            unsigned offset = root_offset(main, map, method_name);
            // Resting Grounds also activates a neighbouring root. Resolve the
            // two adjacent fields by the actual ownership test on this build.
            if ((offset == 0xd0 || offset == 0xd8) && area->ownership) {
                const String *flag = area->ownership;
                if (flag->length > 4 && flag->characters[3] == 'R') {
                    offset = flag->characters[4] == 'e' ? 0xd8 : 0xd0;
                }
            }
            if (offset && field(field(map, offset), 0x10)) {
                Object (*const localize)(Object, Object, Object, Object) = (void *)(main + 0x3eca28);
                Object title = key && sheet ? localize(0, key, sheet, 0) : 0;
                if (copy_title(area, title, 0, false) || copy_title(area, method_name, 8, true)) {
                    area->offset = offset;
                }
            }
        }
    }
    Object mapped_list = field(field(hero, 0x480), 0xac8);
    Object *previous_list = (void *)(main + HK_MAP_MAPPED_LIST);
    if (mapped_list && mapped_list != *previous_list) {
        *previous_list = mapped_list;
        ++*(unsigned *)(main + HK_MAP_SAVE_EPOCH);
    }
    area->owned = 0;
    if (!area->offset) {
        return;
    }
    bool (*const has_map)(Object, Object, Object) = (void *)(main + 0x7bfb68);
    if (area->ownership && !has_map(manager, area->ownership, 0)) {
        return;
    }
    area->owned = 1;
    area->slot = 1 + (area->offset - 0x80) / 8;

    // Amortize layout discovery. One additional mapped scene per sample.
    Object *sample = (Object *)(main + HK_MAP_SCAN_ROOM);
    *sample = 0;
    Array *items = field(mapped_list, 0x10);
    if (items) {
        unsigned count = *(unsigned *)((uintptr_t)mapped_list + 0x18);
        unsigned *index = (unsigned *)(main + HK_MAP_SCAN_INDEX);
        if (count && count <= items->count) {
            *index = (*index + 1) % count;
            *sample = items->items[*index];
        }
    }
}
