# AE2 Search Drag

A small client-side Forge mod for **Minecraft 1.20.1** that lets you drag an item (or fluid) from
**JEI, EMI or REI** onto the search box of an **Applied Energistics 2** terminal. The box gets the
item's name, and the terminal filters as if you had typed it.

![Dragging from JEI](docs/searchdrag-jei-dragging.png) ![Dropped](docs/searchdrag-jei-dropped.png)

* Works with the ME terminal, crafting terminal, pattern encoding terminal and pattern access
  terminal. It also works with addon terminals built on AE2's screens, as long as they keep their
  search box in a field with "search" in its name (as AE2 does).
* The search box is highlighted green while you drag, like other drop targets.
* AE2's own drag targets (filter slots, pattern slots) keep working. The mod adds a drop target and
  replaces nothing.
* If AE2 is set to use the item list's search box instead of its own, AE2 hides its box, so there's
  nothing to drop onto.
* Client only. Servers don't need it, and you can join servers that don't have it.

## Requirements

* Forge 47.x (Minecraft 1.20.1)
* Applied Energistics 2 15.x
* At least one of JEI 15.x (recent builds: they allow more than one ghost-ingredient handler per
  screen), EMI 1.1.x or REI 12.x

## Build

```bash
./gradlew build      # → build/libs/ae2-search-drag-1.0.0.jar
```

The JEI, EMI and REI APIs are pulled from Modrinth's Maven at compile time. Nothing is bundled.

## Dev client and self-test

```bash
./gradlew runClient                 # AE2 + JEI
./gradlew runClient -Pviewer=emi    # or emi / rei
```

With `SEARCHDRAG_SELFTEST=terminal` (or `crafting`, `pattern`, `access`) set, the dev-only
`src/devtest` mod creates a flat creative world, builds a powered AE2 terminal and opens it. While
the terminal is open it writes the search box's position and text to `run/searchdrag-test/state.txt`,
so a real mouse drag can be scripted (for example with `xdotool` under Xvfb) and checked. It was
tested that way with JEI 15.75, EMI 1.1.24 and REI 12.1.785 on AE2 15.4.12.

## License

MIT. See [LICENSE](LICENSE).
