# CARMA build of libasnapplication.so (TCR and TCM)

[CARMA Cloud](https://github.com/usdot-fhwa-stol/carma-cloud) uses this library to convert the CARMA
Traffic Control Request (TCR) and Traffic Control Message (TCM) between UPER and XER. The main
build has no TCR or TCM: in the J2735 2024 schema, TestMessage04 and TestMessage05 are empty.

This folder builds a second version of `libasnapplication.so`. It uses the same C API
([src/convert.c](../src/convert.c)), compiled against STOL's J2735 2024 library
(`stol-j2735-2024-carma`), which defines TCR as TestMessage04 (message ID 244) and TCM as
TestMessage05 (message ID 245). The main build and the Java library are not changed.

## Files

| File | What it does |
|---|---|
| [CMakeLists.txt](CMakeLists.txt) | Builds `libasnapplication.so` against the stol-j2735 package and runs the tests |
| [pdu_collection.c](pdu_collection.c) | The list of types that `convert.c` searches by name. The stol-j2735 package is built without it, so it is added here. |
| [test/convert_test.c](test/convert_test.c) | C tests with a sample TCR and TCM |
| [Dockerfile](Dockerfile) | Installs the stol-j2735 package, builds, tests, and outputs the libraries |

## Build

From the repo root:

```bash
docker build -f carma/Dockerfile --output type=local,dest=carma-out .
```

`carma-out` gets `libasnapplication.so` and the stol-j2735 library it needs
(`libstol-j2735-2024-carma.so.1`). Keep them in the same folder: `libasnapplication.so` looks for
the stol-j2735 library next to itself. The Docker build fails if a test fails.

Without Docker, on Ubuntu 22.04 or later with the `stol-j2735-2024-carma-1` package installed:

```bash
cmake -S carma -B build-carma
cmake --build build-carma
ctest --test-dir build-carma --output-on-failure
cmake --install build-carma --prefix carma-out
```

The Dockerfile pins the stol-j2735 package by its SHA-256, because every build of it has version
0.0.1. If STOL publishes a new build, the check fails: review the new package, then update
`STOL_J2735_SHA256`.

## Use from Java

```java
MessageFrameCodec codec = new MessageFrameCodec(262144L, 8192L, 256L, Path.of("/opt/ffm/libasnapplication.so"));
String tcrXer = codec.uperToXer(tcrUper);
byte[] tcmUper = codec.xerToUper(tcmXer);
```

`MessageFrameCodecCarmaTest` tests this. It runs when `CARMA_LIBASNAPPLICATION` is set to the
library's path, and is skipped otherwise.

## CI and releases

The [CARMA workflow](../.github/workflows/carma.yml) builds and tests the library on every pull
request and push. On a published release, it attaches `j2735-ffm-carma-linux-amd64.tar.gz` (the two
libraries and the Java jar) and its `.sha256` file to the release. They can be downloaded without a
token, for example in a Dockerfile:

```dockerfile
ADD --checksum=sha256:<SHA-256> \
    https://github.com/usdot-jpo-ode/j2735-ffm-java/releases/download/<tag>/j2735-ffm-carma-linux-amd64.tar.gz /tmp/
```

## Known issue

A TCM with more than 200 path nodes encodes to UPER, but decoding that UPER fails, although the
schema allows 255. This comes from the stol-j2735 library. CARMA Cloud sends at most 200 nodes per
TCM. The tests check 200 nodes both ways, and 255 nodes from XER to UPER only.
