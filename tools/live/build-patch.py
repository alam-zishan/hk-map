#!/usr/bin/env python3
"""Build only the IPS32 patch for the verified Switch executable."""
import argparse
from pathlib import Path
import shutil
import struct
import subprocess
import tempfile

BUILD = "155C8506C654FB4DB14CC3AA668D029E"
HOOK = 0x79F87C
PADDING = 0x1713800
PADDING_END = 0x1714000
SDK_BUILD = "8BB65519BC6399AB432E0BA7CDB16E2B0C16A6D8"
SDK_BASE = 0x2D18000  # SDK relative to the main NSO
SDK_PADDING = 0x3DE8B8
SDK_PADDING_END = 0x3DF000
SDK_STATE_ENTRY = SDK_BASE + SDK_PADDING
RENDER_BUILD = "80D47EC27D36E0FE5B5643C07D7065131F1215DF"
RENDER_BASE = 0x2657000  # subsdk0 follows the main module
RENDER_PADDING = 0x2F45B4
RENDER_PADDING_END = 0x2F5000
RESOLVER_BUILD = "0923E361F72CAD629BD0149FC54D62255DF7A871"
RESOLVER_PADDING = 0x17A0
RESOLVER_BASE = -0x4000
RESOLVER_PADDING_END = 0x2000
REGION_MAGIC = 0x484B4D37
BENCH_HOOK = 0x7BFD98
DEBUG_LOG = 0x2D18000 + 0xA9DF4
SOCKET_INIT_CHECK = 0xB4D3B8
SOCKET_INIT_ENABLED = 0xB4D3E0
CALLS = (
    0x9EAFF4,  # UnityEngine.Time.get_frameCount
    0xA5A514,  # Component.get_transform
    0x9EC020,  # Transform.get_position
    0x9D6408,  # SceneManager.GetActiveScene
    0x9D5CC4,  # Scene.GetNameInternal
    DEBUG_LOG,  # nnSdk base relative to main, plus its debug thunk
    HOOK + 4,
)
STATE_PROBE_CALLS = (DEBUG_LOG, 0x86462C, DEBUG_LOG)
CAPTURE_CALLS = (
    0x9926BC,  # GameObject.GetComponent<GameMap>
    0x6F2C70,  # GameObject.get_activeInHierarchy
    DEBUG_LOG,
    0x51D84,  # il2cpp object_new
    0x6F2110,  # GameObject default constructor
    0x6C77FC,  # System.Object.GetType
    0x6F230C,  # GameObject.AddComponent(Type)
    0xA56DFC,  # Camera.CopyFrom
    0xA53E80,  # Behaviour.set_enabled
    0xA55DB4,  # Camera.INTERNAL_get_worldToCameraMatrix
    0xA55E8C,  # Camera.INTERNAL_set_worldToCameraMatrix
    0xA55F8C,  # Camera.INTERNAL_get_projectionMatrix
    0xA56064,  # Camera.INTERNAL_set_projectionMatrix
    0xA561FC,  # Camera.set_clearFlags
    0xA55870,  # Camera.INTERNAL_set_backgroundColor
    0x9040B8,  # RenderTexture.GetTemporary
    0x51D84,  # il2cpp object_new
    0x9E9BE0,  # Texture2D constructor
    0xA55BEC,  # Camera.set_targetTexture
    0xF12CB4,  # RenderTexture::get_active native binding
    0xA56C24,  # Camera.Render
    0xF12CCC,  # RenderTexture::set_active native binding
    0xF10060,  # Texture2D::INTERNAL_CALL_ReadPixels
    0xF12CCC,  # RenderTexture::set_active native binding
    0xA55BEC,  # Camera.set_targetTexture
    0x9EA8F0,  # Texture2D.EncodeToPNG
    0x8F2080,  # Object.Destroy(Texture2D)
    DEBUG_LOG,
    0x9041C4,  # RenderTexture.ReleaseTemporary
    0x8F2080,  # Object.Destroy(GameObject)
)
HIDDEN_CAPTURE_CALLS = (
    0x6C77FC,  # System.Object.GetType
    0x68A394,  # System.MonoType.get_BaseType
    0x6F2804,  # GameObject.GetComponentsInChildren(Type, bool)
    0x6F2BA0,  # GameObject.SetActive
    0x6C77FC,  # System.Object.GetType
    0x6F230C,  # GameObject.AddComponent
    0x6F2A6C,  # GameObject.get_transform
    0x8F32D8,  # Object.Instantiate(Object, Transform, bool)
    0x7C0228,  # GameMap.SetupMap
    0x8F219C,  # Object.DestroyImmediate
    0x6F2A6C,  # GameObject.get_transform
    0x6C77FC,  # System.Object.GetType
    0x6F2804,  # GameObject.GetComponentsInChildren(Type, bool)
    0xA5A64C,  # Component.get_gameObject
    0x6F2B34,  # GameObject.set_layer
    0x6F2BA0,  # GameObject.SetActive
    0xA55644,  # Camera.set_cullingMask
    0x6F2BA0,  # GameObject.SetActive
    0x6F2BA0,  # GameObject.SetActive
)


def branch(source, target, link=False):
    delta = target - source
    if delta % 4 or not -(1 << 27) <= delta < (1 << 27):
        raise ValueError(f"Unreachable branch target: {target:#x}")
    opcode = 0x94000000 if link else 0x14000000
    return struct.pack("<I", opcode | ((delta // 4) & 0x03FFFFFF))


def record(address, data):
    # Eden includes the NSO header in the IPS address space.
    return struct.pack(">IH", address + 0x100, len(data)) + data


def verify_capture_flow(data, flow, publish_capture, paced, project):
    region_call, region, resume = struct.unpack_from("<3I", flow)
    if not region_call + 8 == resume < region < len(data):
        raise ValueError("Capture code must follow the game's original update trampoline")
    expected = branch(region_call, region, link=True) + branch(region_call + 4, resume)
    if data[region_call:resume] != expected:
        raise ValueError("The capture call must return to the game's original update")
    if publish_capture:
        state_call, state = struct.unpack_from("<2I", flow, 12)
        # Reload the saved frame count before testing the image capture interval.
        reload_frame = struct.pack("<I", 0xB9407BE1)  # ldr w1, [sp, #120]
        if not state_call < region_call < resume or (not project and not resume < state < len(data)):
            raise ValueError("Capture state must return to the image capture check")
        state_branch = struct.pack("<I", 0xA700005D) if project else branch(state_call, state, link=True)
        if data[state_call:state_call + 8] != state_branch + reload_frame:
            raise ValueError("Capture state must restore the frame count on return")
    if paced:
        drain_call, drain = struct.unpack_from("<2I", flow, 20 if publish_capture else 12)
        reload_frame = struct.pack("<I", 0xB9407BE0)  # ldr w0, [sp, #120]
        if not drain_call < region_call < resume < drain < region:
            raise ValueError("The PNG queue must drain before the position sample")
        if data[drain_call:drain_call + 8] != branch(drain_call, drain, link=True) + reload_frame:
            raise ValueError("The PNG queue must restore the frame count on return")


def patch_calls(data, calls, base):
    offsets = {}
    for index, target in calls.items():
        placeholder = struct.pack("<I", 0xA7000000 + index)
        offset = data.index(placeholder)
        if data.count(placeholder) != 1:
            raise ValueError(f"Ambiguous branch placeholder: {index}")
        offsets[index] = offset
        data[offset:offset + 4] = branch(base + offset, target, link=index not in (7, 0x80))
    return offsets


def llvm_tool(name, explicit=None, objcopy=None):
    """Use the same LLVM installation for clang, objcopy and readelf when possible."""
    if explicit:
        candidates = [explicit]
    elif objcopy:
        path = Path(objcopy)
        # Debian and Ubuntu may install only versioned commands, e.g. llvm-objcopy-20.
        suffix = path.name[len("llvm-objcopy"):] if path.name.startswith("llvm-objcopy-") else ""
        candidates = [str(path.with_name(name + suffix)), name + suffix, name]
    else:
        candidates = [name, name + "-20"]
    for candidate in candidates:
        resolved = shutil.which(candidate)
        if resolved:
            return resolved
    raise SystemExit(f"Cannot find {explicit or name}. Put LLVM's bin directory on PATH.")


def compile_c_payload(toolchain, objcopy, folder, source, defines, entry):
    obj = folder / source.with_suffix(".o").name
    subprocess.run([*toolchain, "-std=c11", "-Oz", "-ffreestanding", "-fno-stack-protector",
                    "-fno-unwind-tables", "-fno-asynchronous-unwind-tables", "-Wall", "-Wextra", "-Werror",
                    *defines, source, "-o", obj], check=True)
    readelf = llvm_tool("llvm-readelf", objcopy=objcopy)
    sections = subprocess.check_output([readelf, "--relocations", "--symbols", obj], text=True)
    symbols = dict(
        (fields[-1], int(fields[1], 16))
        for line in sections.splitlines() if len(fields := line.split()) == 8
        and fields[3] == "FUNC" and fields[6] != "UND"
    )
    if "There are no relocations" not in sections or entry not in symbols:
        raise ValueError(f"{source.name} must be self-contained and define {entry}\n{sections}")
    subprocess.run([objcopy, "-O", "binary", "--only-section=.text", obj, obj.with_suffix(".bin")], check=True)
    return obj.with_suffix(".bin").read_bytes(), symbols


def build_project_payload(clang, objcopy, folder, visuals, compass):
    directory = Path(__file__).resolve().parent
    state = folder / "project-state.o"
    toolchain = [clang, "-target", "aarch64-none-elf", "-c"]
    state_defines = ["-DHK_MAP_CAPTURE_PROJECT"]
    if visuals:
        state_defines.append("-DHK_MAP_CAPTURE_VISUALS")
    if compass:
        state_defines.append("-DHK_MAP_CAPTURE_COMPASS")
    marker_options = ["-fno-vectorize", "-fno-slp-vectorize"]
    if compass:
        marker_options.append("-DHK_MAP_CAPTURE_COMPASS")
    subprocess.run([*toolchain, *state_defines, directory / "project.S", "-o", state], check=True)
    marker, symbols = compile_c_payload(toolchain, objcopy, folder, directory / "project.c",
                                         marker_options, "project_marker")
    subprocess.run([objcopy, "-O", "binary", "--only-section=.text", state, state.with_suffix(".bin")], check=True)
    code = bytearray(state.with_suffix(".bin").read_bytes())
    magic = REGION_MAGIC if compass else 0x484B4D31 + visuals
    if not code or len(code) % 4 or code[4:8] != struct.pack("<I", magic):
        raise ValueError("Missing or unaligned SDK state entry")
    marker_base = SDK_STATE_ENTRY + len(code)
    calls = {0x3E: DEBUG_LOG, 0x5C: marker_base + symbols["project_marker"]}
    if visuals:
        calls.update(enumerate((0x6F2804, 0xA53E80, SDK_BASE + 0x386800, 0x8F219C, 0x6F2BA0,
                                0x88E1C0, 0x9734F8), start=0x70))
        calls[0x78] = DEBUG_LOG
    if compass:
        calls[0x5C] = PADDING + 0x748
        calls[0x86] = PADDING + 0x790
        calls[0x80] = marker_base + symbols["calibrate_region"]
        calls[0x84] = marker_base + symbols["publish_position"]
    patch_calls(code, calls, SDK_STATE_ENTRY)
    code += marker
    if SDK_PADDING + len(code) > SDK_PADDING_END:
        raise ValueError(f"Projection needs {len(code)} of {SDK_PADDING_END - SDK_PADDING} bytes")
    return code, marker_base + symbols["project_marker"], calls.get(0x84)


def build_render_payload(clang, objcopy, folder):
    code, symbols = compile_c_payload([clang, "-target", "aarch64-none-elf", "-c"], objcopy, folder,
                                      Path(__file__).with_name("capture-region.c"), [], "prepare_region")
    payload = struct.pack("<I", REGION_MAGIC) + code
    if RENDER_PADDING + len(payload) > RENDER_PADDING_END:
        raise ValueError(f"Renderer needs {len(payload)} bytes of subsdk0 padding")
    base = RENDER_BASE + RENDER_PADDING + 4
    return payload, base + symbols["prepare_region"], base + symbols["select_tile"]


def build_resolver_payload(clang, objcopy, folder):
    code, symbols = compile_c_payload([clang, "-target", "aarch64-none-elf", "-c"], objcopy, folder,
                                      Path(__file__).with_name("resolve-area.c"),
                                      ["-fno-vectorize", "-fno-slp-vectorize"], "resolve_area")
    payload = struct.pack("<I", REGION_MAGIC) + code
    if RESOLVER_PADDING + len(payload) > RESOLVER_PADDING_END:
        raise ValueError(f"Area resolver needs {len(payload)} bytes of rtld padding")
    return payload, RESOLVER_BASE + RESOLVER_PADDING + 4 + symbols["resolve_area"]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--clang", help="Clang executable. Defaults to the LLVM toolchain containing objcopy.")
    parser.add_argument("--objcopy", help="LLVM objcopy executable. Defaults to llvm-objcopy or llvm-objcopy-20.")
    parser.add_argument("--output", type=Path, default=Path(__file__).resolve().parents[2] / "build")
    probes = parser.add_mutually_exclusive_group()
    probes.add_argument("--map-state-probe", action="store_true", help="Log map state and the bench update result.")
    probes.add_argument("--capture-lookup", action="store_true", help="Check native map object lookup without rendering.")
    probes.add_argument("--capture-probe", action="store_true", help="Capture the native Ancient Basin HUD.")
    probes.add_argument("--capture-paced", action="store_true", help="Capture the native HUD and log one PNG chunk per frame.")
    probes.add_argument("--capture-feed", action="store_true", help="Capture and publish the Ancient Basin HUD.")
    probes.add_argument("--capture-hidden", action="store_true", help="Capture the isolated native Ancient Basin map.")
    probes.add_argument("--capture-project", action="store_true", help="Capture the isolated map and project the native player marker.")
    probes.add_argument("--socket-probe", action="store_true", help="Check the running game's loopback socket service.")
    probes.add_argument("--capture-guard", action="store_true", help="Inspect the Basin hierarchy and its managed scripts.")
    probes.add_argument("--capture-visuals", action="store_true", help="Render the audited copy of the Basin map.")
    probes.add_argument("--capture-pinned", action="store_true", help="Cache the native L1 HUD with live player coordinates.")
    probes.add_argument("--capture-mask-probe", action="store_true", help="Inspect the off-screen camera with all layers visible.")
    probes.add_argument("--capture-layer-probe", action="store_true", help="Render the audited map copy on layer 30.")
    probes.add_argument("--capture-camera-probe", action="store_true", help="Create the off-screen camera after activating its private root.")
    probes.add_argument("--capture-compass", action="store_true", help="Capture the native L1 HUD without its baked compass.")
    args = parser.parse_args()
    args.objcopy = llvm_tool("llvm-objcopy", args.objcopy)
    args.clang = llvm_tool("clang", args.clang, args.objcopy)
    pinned = args.capture_pinned or args.capture_compass
    # Keep render-stage debug strings in the probes. The live build uses
    # that space for the direct copy and still logs the PNG fallback.
    trace_capture = args.capture_probe or args.capture_paced or args.capture_pinned
    visuals = args.capture_visuals or args.capture_mask_probe or args.capture_layer_probe or args.capture_camera_probe
    hidden = args.capture_hidden or args.capture_project or visuals
    project_mode = args.capture_project or visuals or pinned
    capture = args.capture_lookup or trace_capture or args.capture_compass or args.capture_feed or hidden or args.socket_probe or args.capture_guard
    publish_capture = args.capture_feed or hidden or project_mode
    paced = args.capture_paced or project_mode
    project = None
    render = None
    resolver = None

    with tempfile.TemporaryDirectory(prefix="hk-map-build-") as temporary:
        obj = Path(temporary) / "position.o"
        raw = obj.with_suffix(".bin")
        source = Path(__file__).with_name("position.S")
        command = [args.clang, "-target", "aarch64-none-elf", "-c", source, "-o", obj]
        if args.map_state_probe:
            command.append("-DHK_MAP_STATE_PROBE")
        if capture:
            command.append("-DHK_MAP_CAPTURE_PROBE")
        if args.capture_lookup:
            command.append("-DHK_MAP_CAPTURE_LOOKUP")
        if args.socket_probe:
            command.append("-DHK_MAP_SOCKET_PROBE")
        if args.capture_guard:
            command.append("-DHK_MAP_CAPTURE_GUARD")
        if trace_capture:
            command.append("-DHK_MAP_CAPTURE_TRACE")
        if paced:
            command.append("-DHK_MAP_CAPTURE_PACED")
        if publish_capture:
            command.append("-DHK_MAP_CAPTURE_FEED")
        if hidden:
            command.append("-DHK_MAP_HIDDEN_CAPTURE")
        if pinned:
            command.append("-DHK_MAP_CAPTURE_PINNED")
        if args.capture_compass:
            command.append("-DHK_MAP_CAPTURE_COMPASS")
            resolver, resolver_entry = build_resolver_payload(args.clang, args.objcopy, Path(temporary))
            render, render_entry, tile_entry = build_render_payload(args.clang, args.objcopy, Path(temporary))
        if project_mode:
            command.append("-DHK_MAP_CAPTURE_PROJECT")
            if visuals:
                command.append("-DHK_MAP_CAPTURE_VISUALS")
            project, project_entry, publish_entry = build_project_payload(args.clang, args.objcopy, Path(temporary), visuals, args.capture_compass)
        if args.capture_mask_probe:
            command.append("-DHK_MAP_CAPTURE_WIDE_MASK")
        if args.capture_layer_probe:
            command.append("-DHK_MAP_CAPTURE_LAYER30")
        if args.capture_camera_probe:
            command.append("-DHK_MAP_CAPTURE_ACTIVE_CAMERA")
        subprocess.run(command, check=True)
        copy_command = [args.objcopy, "-O", "binary", "--only-section=.text"]
        flow = obj.with_suffix(".flow")
        if capture:
            copy_command.append(f"--dump-section=.hkmap_flow={flow}")
        subprocess.run([*copy_command, obj, raw], check=True)
        data = bytearray(raw.read_bytes())
        if capture:
            verify_capture_flow(data, flow.read_bytes(), publish_capture, paced, project_mode)

    if PADDING + len(data) > PADDING_END:
        raise ValueError("Position code exceeds the verified executable padding")
    calls = dict(enumerate(CALLS, start=1))
    if args.map_state_probe:
        calls.update(enumerate(STATE_PROBE_CALLS, start=8))
    if args.socket_probe:
        calls.update(enumerate((0x1711910, 0x1711970, 0x1711A10, 0x1711930, DEBUG_LOG), start=0x60))
    elif args.capture_guard:
        calls.update(enumerate((0x9926BC, 0x6C77FC, 0x68A394, 0x6F2804, DEBUG_LOG), start=0x66))
    elif args.capture_lookup:
        calls.update(enumerate(CAPTURE_CALLS[:3], start=0x20))
        calls[0x54] = DEBUG_LOG
    elif capture:
        calls.update(enumerate(CAPTURE_CALLS, start=0x20))
    if project_mode:
        calls[0x5D] = SDK_STATE_ENTRY
    elif publish_capture:
        calls[0x3E] = DEBUG_LOG
    if trace_capture:
        calls.update(dict.fromkeys(range(0x55, 0x59), DEBUG_LOG))
    if paced:
        calls.update(enumerate((0x5C300, 0x5C304, 0x5C2FC), start=0x59))
    if hidden:
        del calls[0x21]
        calls.update(enumerate(HIDDEN_CAPTURE_CALLS, start=0x40))
    if visuals:
        for index in (0x42, 0x49, 0x51):
            del calls[index]
        calls[0x77] = SDK_STATE_ENTRY + 8
        calls[0x58] = DEBUG_LOG
    if args.capture_compass:
        for index in (0x21, *range(0x23, 0x2f)):
            del calls[index]
        del calls[0x22]
        calls[0x89] = tile_entry
        calls[0x8A] = publish_entry
        calls[0x81] = render_entry
        calls[0x52] = 0x6F2BA0
        calls[0x83] = DEBUG_LOG
        calls[0x85] = resolver_entry
        calls[0x87] = calls[0x88] = project_entry
    offsets = patch_calls(data, calls, PADDING)

    entries = [record(HOOK, branch(HOOK, PADDING)), record(PADDING, data)]
    if args.capture_compass:
        # Use Unity's existing socket setup and shutdown in this title.
        entries.insert(1, record(SOCKET_INIT_CHECK, branch(SOCKET_INIT_CHECK, SOCKET_INIT_ENABLED)))
    folder = args.output
    if args.map_state_probe:
        # The three trampoline instructions before PlayerData.UpdateGameMap are fixed.
        bench_entry = PADDING + offsets[9] - 12
        entries.insert(1, record(BENCH_HOOK, branch(BENCH_HOOK, bench_entry)))
        folder = folder / "map-state-probe"
    if args.capture_probe:
        folder = folder / "capture-probe"
    if args.capture_paced:
        folder = folder / "capture-paced"
    if args.capture_lookup:
        folder = folder / "capture-lookup"
    if args.capture_feed:
        folder = folder / "capture-feed"
    if args.capture_hidden:
        folder = folder / "capture-hidden"
    if args.capture_project:
        folder = folder / "capture-project"
    if args.capture_visuals:
        folder = folder / "capture-visuals"
    if args.capture_mask_probe:
        folder = folder / "capture-mask-probe"
    if args.capture_layer_probe:
        folder = folder / "capture-layer-probe"
    if args.capture_camera_probe:
        folder = folder / "capture-camera-probe"
    if args.capture_pinned:
        folder = folder / "capture-pinned"
    if args.capture_compass:
        folder = folder / "capture-compass"
    if args.socket_probe:
        folder = folder / "socket-probe"
    if args.capture_guard:
        folder = folder / "capture-guard"
    path = folder / "HK Map Live" / "exefs" / f"{BUILD}.ips"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(b"IPS32" + b"".join(entries) + b"EEOF")
    print(path)
    if project is not None:
        sdk_path = path.with_name(f"{SDK_BUILD}.ips")
        sdk_path.write_bytes(b"IPS32" + record(SDK_PADDING, project) + b"EEOF")
        print(sdk_path)
    if render is not None:
        render_path = path.with_name(f"{RENDER_BUILD}.ips")
        render_path.write_bytes(b"IPS32" + record(RENDER_PADDING, render) + b"EEOF")
        print(render_path)

    if resolver is not None:
        resolver_path = path.with_name(f"{RESOLVER_BUILD}.ips")
        resolver_path.write_bytes(b"IPS32" + record(RESOLVER_PADDING, resolver) + b"EEOF")
        print(resolver_path)


if __name__ == "__main__":
    main()
