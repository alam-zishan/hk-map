#define HK_MAP_BASIN 1
#define HK_MAP_WATERWAYS 2
#define HK_MAP_PROJECTION 0x2656de0
#define HK_MAP_COMPLETED_REVISIONS 0x2656e40
#define HK_MAP_RETRY_FRAME 0x2656e50
#define HK_MAP_POSITION_SOCKET 0x2656e58

#ifdef __ASSEMBLER__
.macro map_region zone, region
    cmp \zone, #19 // Abyss
    ccmp \zone, #29, #4, ne // Lower Tram
    cset \region, eq
    cmp \zone, #39 // Isma's Grove
    ccmp \zone, #23, #4, ne // Waterways
    orr \zone, \region, #2
    csel \region, \zone, \region, eq
.endm
#endif
