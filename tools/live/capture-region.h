// Writable alignment padding, after the transfer queue and before subsdk0.
// Every GameMap area field (0x80..0xe8) has its own fixed slot.
#define HK_MAP_CACHE_SIZE 14
#define HK_MAP_PROJECTION 0x2656de0
#define HK_MAP_COMPLETED_REVISIONS 0x2656ec0
#define HK_MAP_RETRY_FRAME 0x2656f30
#define HK_MAP_POSITION_SOCKET 0x2656f68
#define HK_MAP_ACTIVE 0x2656f70
#define HK_MAP_ACTIVE_ROOT 32
#define HK_MAP_ACTIVE_SLOT 36
#define HK_MAP_ACTIVE_OWNED 40
#define HK_MAP_ACTIVE_ZONE 44
#define HK_MAP_ACTIVE_NAME 48
#define HK_MAP_SAVE_EPOCH 0x2656fc8
#define HK_MAP_MAPPED_LIST 0x2656fd0
#define HK_MAP_SCAN_ROOM 0x2656fd8
#define HK_MAP_SCAN_INDEX 0x2656fe0
#define HK_MAP_PREFETCH 0x2656fe4
#if HK_MAP_PREFETCH + 28 > 0x2657000 || HK_MAP_RETRY_FRAME + 4 * HK_MAP_CACHE_SIZE > HK_MAP_POSITION_SOCKET
#error "Native cache exceeds module padding"
#endif
