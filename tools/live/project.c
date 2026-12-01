// Read the native marker coordinates for the verified Switch build.
#include <stdbool.h>
#include <stdint.h>
#include "capture-region.h"

typedef void *Object;

typedef struct {
    float x, y, z;
} Vector3;

typedef struct {
    Vector3 center;
    Vector3 extents;
} Bounds;

#ifdef HK_MAP_CAPTURE_COMPASS
void publish_position(uintptr_t main, const char *data, uintptr_t length, uint32_t frame) {
    unsigned *socket_slot = (unsigned *)(main + HK_MAP_POSITION_SOCKET);
    if (!*(const bool *)(main + 0x25ac38c)) { // Unity socket subsystem readiness flag.
        *socket_slot = 0;
        return;
    }
    if (!*socket_slot) {
        if (frame % 32 != 0) {
            return;
        }
        int (*const open_socket)(int, int, int) = (void *)(main + 0x1711910);
        const int socket = open_socket(2, 2, 17); // AF_INET, SOCK_DGRAM, IPPROTO_UDP.
        if (socket < 0) {
            return;
        }
        *socket_slot = (unsigned)socket + 1;
    }
    uint64_t loopback = UINT64_C(0x0100007fbaa60210); // Switch sockaddr_in for 127.0.0.1:42682.
    __asm__("" : "+r"(loopback)); // Keep the address out of a separate literal pool.
    const uint64_t destination[] = {loopback, 0};
    intptr_t (*const send_to)(int, const void *, uintptr_t, int, const void *, unsigned) =
        (void *)(main + 0x1711a20);
    int socket = (int)(*socket_slot - 1);
    send_to(socket, data, length, 0x80, destination, sizeof(destination)); // MSG_DONTWAIT.
    if (frame % 8 != 0) {
        return;
    }
    uint32_t request[2];
    intptr_t (*const receive_from)(int, void *, uintptr_t, int, void *, unsigned *) =
        (void *)(main + 0x1711a00);
    if (receive_from(socket, request, sizeof(request), 0x80, 0, 0) == sizeof(request)
            && request[0] == 0x31504d48 && frame - request[1] < 16) { // HMP1 and a recent position frame.
        unsigned slot = *(const unsigned *)(main + HK_MAP_ACTIVE + HK_MAP_ACTIVE_SLOT);
        if (slot) {
            ((uint64_t *)(main + HK_MAP_COMPLETED_REVISIONS))[slot - 1] = 0;
        }
    }
}

typedef struct {
    uint64_t revision;
    Vector3 origin, horizontal, vertical;
} MapProjection;

_Static_assert(sizeof(MapProjection) * HK_MAP_CACHE_SIZE == HK_MAP_COMPLETED_REVISIONS - HK_MAP_PROJECTION,
               "Projection slots must end before completed revisions");

static MapProjection *capture_projection(uintptr_t main, unsigned region) {
    // Writable module padding after the image queue.
    return (MapProjection *)(main + HK_MAP_PROJECTION) + region - 1;
}
#endif

static Object field(Object object, unsigned offset) {
    return *(Object *)((uintptr_t)object + offset);
}

static bool native_object(Object object) {
    return object && field(object, 0x10); // UnityEngine.Object.m_CachedPtr
}

uint64_t project_marker(uintptr_t main, Object hero,
#ifdef HK_MAP_CAPTURE_COMPASS
                        unsigned region, uint64_t revision,
#endif
                        float hero_x, float hero_y) {
    Object (*const get_component)(Object, Object) = (void *)(main + 0x9926bc);
    Object (*const object_transform)(Object, Object) = (void *)(main + 0x6f2a6c);
    Object (*const component_object)(Object, Object) = (void *)(main + 0xa5a64c);
    Object (*const find)(Object, Object, Object) = (void *)(main + 0x9ee1b0);
    bool (*const active_self)(Object, Object) = (void *)(main + 0x6f2c0c);
    Object (*const sprite)(Object, Object) = (void *)(main + 0x9db794);
    Bounds (*const sprite_bounds)(Object, Object) = (void *)(main + 0x9db264);
    Vector3 (*const local_position)(Object, Object) = (void *)(main + 0x9ec1f8);
#ifndef HK_MAP_CAPTURE_COMPASS
    Object (*const component_transform)(Object, Object) = (void *)(main + 0xa5a514);
    Vector3 (*const transform_point)(Object, Vector3, Object) = (void *)(main + 0x9eddb4);
    Vector3 (*const viewport_point)(Object, Vector3, Object) = (void *)(main + 0xa563d0);
#endif

    Object manager = field(hero, 0x448); // HeroController.gm
    Object player = field(hero, 0x480); // HeroController.playerData
    if (!manager || !player || !*(const bool *)((uintptr_t)player + 0x3e2)) {
        return UINT64_MAX; // PlayerData.equippedCharm_2 is Wayward Compass.
    }
#ifdef HK_MAP_CAPTURE_COMPASS
    const MapProjection *projection = capture_projection(main, region);
    if (projection->revision != revision || !(projection->origin.z > 0)) {
        return UINT64_MAX;
    }
#else
    Object camera_rig = field(manager, 0x70); // GameManager.gameCams
    Object camera = camera_rig ? field(camera_rig, 0x18) : 0; // GameCameras.hudCamera
    if (!native_object(camera)) {
        return UINT64_MAX;
    }
#endif
    Object map = field(manager, 0x98); // GameManager.gameMap
    Object map_method = *(Object *)(main + 0x2567f50);
    if (!native_object(map) || !map_method) {
        return UINT64_MAX;
    }
    Object game_map = get_component(map, map_method);
    if (!native_object(game_map)) {
        return UINT64_MAX;
    }
#ifdef HK_MAP_CAPTURE_COMPASS
    Object area = field(game_map, *(const unsigned *)(main + HK_MAP_ACTIVE + HK_MAP_ACTIVE_ROOT));
#else
    Object area = field(game_map, 0x80); // GameMap.areaAncientBasin
#endif
    const float *scene_rect = (const float *)((uintptr_t)game_map + 0x40);
    Object scene = field(manager, 0x28); // GameManager.sceneName
    if (*(const bool *)((uintptr_t)game_map + 0x78)) { // GameMap.inRoom
        scene = field(game_map, 0x58); // GameMap.doorScene
        scene_rect = (const float *)((uintptr_t)game_map + 0x68);
        hero_x = *(const float *)((uintptr_t)game_map + 0x50);
        hero_y = *(const float *)((uintptr_t)game_map + 0x54);
    }
    if (!native_object(area) || !scene || !(scene_rect[2] > 0 && scene_rect[3] > 0)) {
        return UINT64_MAX;
    }
    Object area_transform = object_transform(area, 0);
    Object room_transform = native_object(area_transform) ? find(area_transform, scene, 0) : 0;
    if (!native_object(room_transform)) {
        return UINT64_MAX;
    }
    Object room = component_object(room_transform, 0);
    Object *sprite_slot = *(Object **)(main + 0x2431858);
    Object sprite_method = sprite_slot ? *sprite_slot : 0;
    if (!native_object(room) || !active_self(room, 0) || !sprite_method) {
        return UINT64_MAX;
    }
    Object renderer = get_component(room, sprite_method);
    Object room_sprite = native_object(renderer) ? sprite(renderer, 0) : 0;
    if (!native_object(room_sprite)) {
        return UINT64_MAX;
    }

    Bounds bounds = sprite_bounds(room_sprite, 0);
    Vector3 room_pos = local_position(room_transform, 0);
    // The native compass update uses the room sprite size and the scene rectangle.
    Vector3 marker = {
        room_pos.x + bounds.extents.x * (2 * (hero_x + scene_rect[0]) / scene_rect[2] - 1),
        room_pos.y + bounds.extents.y * (2 * (hero_y + scene_rect[1]) / scene_rect[3] - 1),
        -1,
    };
#ifdef HK_MAP_CAPTURE_COMPASS
    const Vector3 origin = projection->origin;
    const Vector3 horizontal = projection->horizontal;
    const Vector3 vertical = projection->vertical;
    marker = (Vector3){
        origin.x + marker.x * (horizontal.x - origin.x) + marker.y * (vertical.x - origin.x),
        origin.y + marker.x * (horizontal.y - origin.y) + marker.y * (vertical.y - origin.y),
        origin.z,
    };
#else
    Object map_transform = component_transform(game_map, 0);
    if (!native_object(map_transform)) {
        return UINT64_MAX;
    }
    Vector3 area_pos = local_position(area_transform, 0);
    marker.x += area_pos.x;
    marker.y += area_pos.y;
    marker = transform_point(map_transform, marker, 0);
    marker = viewport_point(camera, marker, 0);
#endif
    marker.y = 1 - marker.y; // Unity's viewport starts at the lower left. Android starts at the upper left.
    if (!(marker.x >= 0 && marker.x <= 1 && marker.y >= 0 && marker.y <= 1 && marker.z > 0)) {
        return UINT64_MAX;
    }
    union { float value; uint32_t bits; } u = { .value = marker.x }, v = { .value = marker.y };
    return u.bits | (uint64_t)v.bits << 32;
}

#ifdef HK_MAP_CAPTURE_COMPASS
void calibrate_region(uintptr_t main, Object camera, Object area_transform, uint64_t revision) {
    Vector3 (*const transform_point)(Object, Vector3, Object) = (void *)(main + 0x9eddb4);
    Vector3 (*const viewport_point)(Object, Vector3, Object) = (void *)(main + 0xa563d0);
    MapProjection *projection = capture_projection(main, (unsigned)(revision >> 56));
    projection->origin = viewport_point(camera, transform_point(area_transform, (Vector3){0, 0, -1}, 0), 0);
    projection->horizontal = viewport_point(camera, transform_point(area_transform, (Vector3){1, 0, -1}, 0), 0);
    projection->vertical = viewport_point(camera, transform_point(area_transform, (Vector3){0, 1, -1}, 0), 0);
    projection->revision = revision;
}
#endif
