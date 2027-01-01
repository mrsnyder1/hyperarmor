# Hyperarmor 0.18.1: source

GPL-3.0, see CREDITS.md. `pack/` holds the shader files; `src/main/resources/pack.zip` is the same folder zipped.

The finished models and textures are not in this repository because of their size. They are in the mod jar, unencrypted: copy `assets/hyperarmor/armor`
and `assets/hyperarmor/textures/armor` from the jar into `src/main/resources/assets/hyperarmor/`. `scripts/` holds the Python and Blender scripts they are
made with (one `build_<suit>.sh` per suit; replace `/path/to` with your own folders).

To build: put `Radiance-0.1.6-alpha-fabric-1.21.4-windows.jar` (from Radiance's CurseForge page) into `libs/`, then run `gradlew build` with Java 21.
