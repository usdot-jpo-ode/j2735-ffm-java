#   Copyright (C) 2026 LEIDOS.
#
#   Licensed under the Apache License, Version 2.0 (the "License");
#   you may not use this file except in compliance with the License.
#   You may obtain a copy of the License at
#
#       http://www.apache.org/licenses/LICENSE-2.0
#
#   Unless required by applicable law or agreed to in writing, software
#   distributed under the License is distributed on an "AS IS" BASIS,
#   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
#   See the License for the specific language governing permissions and
#   limitations under the License.

#
# Builds and tests the CARMA libasnapplication.so (with TCR and TCM). Run from the repo root:
#
#   docker build -f carma/Dockerfile --output type=local,dest=carma-out .
#
# carma-out gets libasnapplication.so and libstol-j2735-2024-carma.so.1. The build fails if a test fails.
#
# Built on Ubuntu 22.04 so the library also runs there (the CARMA Cloud image) and on newer systems.
#
FROM ubuntu:22.04 AS build

# STOL's J2735 2024 library with TCR and TCM, from the release (main) channel of the STOL apt repository.
# Every build of this package is version 0.0.1, so the SHA-256 is what pins it. If STOL publishes a new
# build, this check fails: review the new package, then update the SHA-256.
ARG STOL_J2735_URL="https://s3.amazonaws.com/stol-apt-repository/pool/main/s/st/stol-j2735-2024-carma-1_0.0.1_jammy_amd64.deb"
ARG STOL_J2735_SHA256="f8d27b1b12a4db994ac09e4a9f7c8a366b133e7ab9d1e048bab251a7202370ea"

RUN apt-get update && \
    apt-get install -y --no-install-recommends ca-certificates curl cmake make gcc libc6-dev && \
    curl -fsSL --retry 5 -o /tmp/stol-j2735.deb "${STOL_J2735_URL}" && \
    echo "${STOL_J2735_SHA256}  /tmp/stol-j2735.deb" | sha256sum -c - && \
    apt-get install -y --no-install-recommends /tmp/stol-j2735.deb && \
    rm -rf /tmp/stol-j2735.deb /var/lib/apt/lists/*

WORKDIR /build
COPY src ./src
COPY carma ./carma

RUN cmake -S carma -B build-carma -DCMAKE_BUILD_TYPE=Release && \
    cmake --build build-carma && \
    ctest --test-dir build-carma --output-on-failure && \
    cmake --install build-carma --prefix /out

# Only the built libraries, for docker build --output
FROM scratch
COPY --from=build /out /
