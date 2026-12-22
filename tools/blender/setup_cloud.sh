#!/usr/bin/env bash
set -euo pipefail
# Debian 13 / Ubuntu 24.04, also used by the manual workflow.
if ! command -v blender >/dev/null || ! command -v montage >/dev/null || ! dpkg -s python3-numpy >/dev/null 2>&1; then
    admin=()
    if [ "$(id -u)" != 0 ]; then admin=(sudo); fi
    "${admin[@]}" apt-get update
    "${admin[@]}" apt-get install -y --no-install-recommends blender imagemagick fonts-dejavu-core python3-numpy
fi
blender -b --factory-startup --python-exit-code 1 --python-expr \
 'import bpy, numpy; print("Blender", bpy.app.version_string, "NumPy", numpy.__version__); assert bpy.app.version >= (4, 0, 0)'
