# GPU Dev Accelerator Ultimate

[![License](https://img.shields.io/badge/license-Apache--2.0-blue)](LICENSE) ![Version](https://img.shields.io/badge/version-2026.9.1-green)

> **Free & open source.** Since 2026.8.0 the plugin is completely free — every feature is unlocked for everyone, no license needed — and the source code is available under the Apache License 2.0.

**CUDA, Metal, and OpenCL development for IntelliJ-based IDEs**

Write, compile, inspect, and analyze GPU code in one IDE. Every feature is backed by a
real tool integration (nvcc, compute-sanitizer, Nsight Compute, nvidia-smi) or by
deterministic static analysis — no mock data.

## Features

### Language support (.cu, .cuh, .metal, .cl)
- Syntax highlighting for CUDA C/C++, Metal Shading Language, OpenCL C
- **CUDA code insight via clangd** — go to declaration (Ctrl+B / Ctrl+Click), find usages, hover and
  real compiler diagnostics for `.cu`/`.cuh`, including navigation into CUDA headers (see below)
- Code completion with API signatures for 100+ builtins (runtime API, atomics, warp/simd primitives, barriers)
- Quick documentation (Ctrl+Q) for kernel qualifiers and builtins
- Line/block commenting (Ctrl+/), brace matching
- Live templates: `cukernel`, `cugridstride`, `cucheck`, `culaunch`, `cushared`, `cutime`, `mtlkernel`, `clkernel`

### Toolchain integration (GPU Dev console, background tasks)
- **Compile CUDA File** (Ctrl+Alt+C) — nvcc with configured `-arch`/flags, clickable errors
- **Show PTX** — inspect the code nvcc actually generates for the current file
- **Memory Check** (Ctrl+Alt+M) — compute-sanitizer (or cuda-memcheck) on an executable
- **Profile Executable** (Ctrl+Shift+P) — Nsight Compute (`ncu`) or nvprof report
- **GPU Information** — nvidia-smi device query + Apple GPUs via system_profiler
- **Multi-GPU Topology** (Ctrl+Alt+G) — real link matrix from `nvidia-smi topo -m` with live utilization

### Static analysis
- Inspections: GPU memory leaks (cudaMalloc/cudaFree pairing), unchecked CUDA API calls
  (with a **Wrap in CUDA_CHECK** quick fix), kernel performance heuristics
- **Analyze Kernel** (Ctrl+Alt+O) — strided access, warp divergence, `__syncthreads()` in
  divergent branches, missing bounds checks, missing `__restrict__`, device-side malloc, and more
- **Occupancy Calculator** — theoretical SM occupancy for CC 7.0–9.0 with limiting-factor breakdown
- **Migrate Kernel** — CUDA ⇄ Metal / OpenCL / HIP source-port starting points

## Requirements

- Any IntelliJ-based IDE 2025.3 or newer (build 253+), e.g. IntelliJ IDEA, PyCharm, CLion, WebStorm
- [clangd](https://clangd.llvm.org/installation) for CUDA code insight (`apt install clangd`, `brew install llvm`, …)
- NVIDIA CUDA Toolkit for compile/profile/sanitize features (`nvcc`, `compute-sanitizer`, `ncu` on PATH,
  or set paths in **Settings | Tools | GPU Dev Accelerator**)
- macOS for Apple GPU detection

## Quick start

1. Open a `.cu` file — highlighting, completion, and inspections are active immediately.
2. Type `cukernel` + Tab for a kernel skeleton with a bounds check.
3. `Ctrl+Alt+C` to compile; errors are clickable in the **GPU Dev** tool window.
4. **GPU Dev | Occupancy Calculator** to size your blocks before profiling.

## CUDA code insight (clangd)

When a `.cu`/`.cuh` file is opened the plugin starts clangd (from PATH, or the path set in
**Settings | Tools | GPU Dev Accelerator**) through the IDE's built-in LSP client.

- **Best results:** give clangd a `compile_commands.json` with your real flags, e.g.
  `cmake -DCMAKE_EXPORT_COMPILE_COMMANDS=ON` or `bear -- make`. clangd looks for it in the source
  directory's parents and their `build/` folders; use `--compile-commands-dir=<dir>` in *Extra clangd
  arguments* otherwise.
- **No compile database:** the plugin passes fallback flags (`-xcuda --cuda-path=<detected toolkit>`
  plus the configured `-arch`), so single files and CUDA headers resolve out of the box.
- **nvcc-only flags** in a compile database (`--expt-relaxed-constexpr`, `-rdc=true`, …) are unknown to
  clang; strip them in a project `.clangd`:
  ```yaml
  CompileFlags:
    Remove: [--expt-relaxed-constexpr, -rdc=*, --generate-code*, -forward-unknown-to-host-compiler]
    Add: [--no-cuda-version-check]
  ```
- **CUDA 13+ with clang ≤ 20:** clang does not know the toolkit version and reports
  `use of undeclared identifier cudaConfigureCall` on `kernel<<<…>>>` launches. The fallback flags
  handle this automatically; with a compile database add `[-Xclang, -target-sdk-version=9.2]` to `Add:`.

## Development

```bash
./gradlew detekt test   # static analysis + unit tests
./gradlew runIde        # sandbox IDE
./gradlew buildPlugin   # build/distributions/*.zip
./gradlew verifyPlugin  # JetBrains Plugin Verifier (also run in CI)
```

Requires JDK 21. By default the build downloads the minimum supported IDE (2025.3). To develop
against an IDE you already have installed, create a git-ignored `local.properties`:

```properties
platformLocalPath=/path/to/pycharm
```

## Support

- Issues: https://github.com/JirakJ/gpu-dev-accelerator-ultimate/issues
- Discussions: https://github.com/JirakJ/gpu-dev-accelerator-ultimate/discussions
- Email: support@jakubjirak.com

## Contributing

Issues and pull requests are welcome at https://github.com/JirakJ/gpu-dev-accelerator-ultimate.

## License

Copyright 2026 Jakub Jirák. Licensed under the [Apache License, Version 2.0](LICENSE).
