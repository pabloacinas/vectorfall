#!/usr/bin/env bash
set -euo pipefail
# Debian 13, also used by the manual workflow.
if ! command -v blender >/dev/null || ! command -v montage >/dev/null; then
    admin=()
    if [ "$(id -u)" != 0 ]; then admin=(sudo); fi
    "${admin[@]}" apt-get update
    "${admin[@]}" apt-get install -y --no-install-recommends blender imagemagick fonts-dejavu-core
fi
blender -b --factory-startup --python-exit-code 1 --python-expr \
 'import bpy; print("Blender", bpy.app.version_string); assert bpy.app.version >= (4, 3, 0)'
