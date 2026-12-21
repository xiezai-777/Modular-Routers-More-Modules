# Item artwork

## Newly revised generic items

The shared `*_plate_32.png` module, augment, and upgrade backplates are 32×32 nearest-neighbour 2× versions of Modular Routers 13.2.7 shared item layers. This preserves the original plate appearance at inventory scale while allowing higher-resolution foregrounds. The backplates are bundled under `assets/mr_more_modules/textures/item/base/` and attributed in `META-INF/THIRD-PARTY-LICENSES/Modular-Routers.txt`.

The timing items retain the vanilla clock's `clock_00` frame.

`chemical_transfer_augment` and `chemical_transfer_upgrade` share `advanced_chemical_tank_icon.png`, the exact 32×32 isometric Advanced Chemical Tank from the chemical Mk2 foreground without its tier rails. The augment has a pale blue-gray (`#c7d1e1`) plate; the upgrade uses a deeper slate blue-gray (`#94a9c4`) plate and retains its diagonal cut. Gold contacts and the two plate outlines are unchanged. The editable Texel sources are `art/advanced_chemical_tank_icon.skin.json` and `art/chemical_transfer_*_plate.skin.json`. Mekanism attribution remains in `META-INF/THIRD-PARTY-LICENSES/Mekanism.txt`.

The high-pressure fluid upgrade and its augment were cancelled by the owner and removed from registration, recipes, models, textures, and implementation. They are not supported items.

## Source Module and Component Filter

`source_module` reuses the handoff's 32×32 half-full Source Jar icon, with left and right tier rails in the same positions as Item Sender Mk2. The separate `source_plate` is the approved mulberry (`#ce8cbb`) tint of the shared plate. Their editable sources are `art/source_module.skin.json` and `art/source_plate.skin.json`. This is a visual convention only: the module has a single tier, and has no arrow or top rail.

`component_filter` reuses the handoff's 16×16 C draft at its original resolution. It is based on the Modular Routers 13.2.7 Inspection Filter sprite by Des Herriott, with only the central letter changed; see `META-INF/THIRD-PARTY-LICENSES/Modular-Routers.txt`.

## Existing module artwork

| Item ID | Icon design |
| --- | --- |
| `chemical_module_mk1` | Isometric Mekanism Basic Chemical Tank with a green valve, teal plate, and a left tier rail |
| `chemical_module_mk2` | Isometric Mekanism Advanced Chemical Tank with a red valve, terracotta plate, and left/right tier rails |
| `chemical_module_mk3` | Isometric Mekanism Ultimate Chemical Tank with a purple valve, smoky violet plate, and left/right/top tier rails |
| `chemical_distribution_module` | Small isometric Elite Chemical Tank on a pale moss-green plate, with teal corners that face outward in output mode and inward in input mode |
| `fluid_module_mk3` | Modular Routers Fluid Mk2 bucket and side tier rails, with one additional top tier rail and a bright cyan plate (`#35f4e8` tint) |
| `player_power_module_mk1` | Player head and lightning on the existing warm plate, with side rails matching Item Sender Mk2 |
| `player_power_module_mk2` | Player head and lightning on the existing warm plate, with side and top rails matching Item Sender Mk3; no violet badge |
| `fluid_distribution_module` | Simple 16-grid blue water-drop glyph on a mist-blue plate, with blue corners that face outward in output mode and inward in input mode |

The approved chemical plate tints (`#88d8c6`, `#e3a28e`, `#b39ae4`) are baked into the 16×16 `chemical_plate_mk1`–`mk3` textures from the matching Texel specs in `art/`. Only model `layer1` changes; the original contacts (`layer0`) and the tank / tier-rail sprites (`layer2`) retain their colors. The active fluid overlay and player-power sprites also have matching `.skin.json` sources in `art/`.

The active source for every item is the matching `.skin.json` file in `art/` (Texel). The two distributors use the base model for output and the `_pull` override for input, based on the same direction (including legacy settings) as routing. Their corner motifs are adapted from the two supplied Modular Routers distributor references. Runtime model JSON is in `assets/mr_more_modules/models/item/`. Icons drawn from vanilla sprites keep no local copy of the sprite — their models reference `minecraft:item/...` directly, so `art/` intentionally has no source for them. The custom element models have not been game-verified; static resource checks and in-game rendering must be reported separately.

## PneumaticCraft air modules

Both air modules use a 16×16 grid with a 6×11 canister. Mk2 has a teal band and two side rails. Mk3 has a reinforced body with two red bands and a third rail above the valve. Edit the foregrounds and tinted plates in `art/air_*.skin.json`, then export at 2× using nearest-neighbour scaling for the 32×32 runtime PNGs. Both models use the original Modular Routers contacts at runtime.

## Air Transfer Upgrade

The native 32×32 foreground depicts a reinforced air canister array with three capped canisters and paired red bands. The teal plate uses the Modular Routers upgrade outline, gold contacts and diagonal cut. Editable artwork is in `art/air_transfer_upgrade.skin.json` and `art/air_transfer_upgrade_plate.skin.json`.

## 0.7.0 artwork

The five items are drawn on native 16×16 grids. The four plate layers come from the two 16×16 Modular Routers item layers for the respective family. They keep the original gold contacts and use a new tint on the remaining pixels. The standalone copier has a single layer. The corresponding Texel sources are in `art/`. Each layer was rendered with mc-asset and checked at native resolution.

- Precision Dropper retains the Modular Routers stone face and mouth. Red sight brackets surround it, with a small green lens adapted from LaserIO's sensor button.
- Light reworks the lit yellow lamp from Actually Additions into a compact square lamp with a two-tone metal frame, warm corner clips and a glass reflection.
- Efficiency adapts the gold lightning bolt on the Modular Routers Energy Upgrade. A new green leaf and vein wrap its left edge.
- Adaptive uses the clock outline from the Modular Routers Sync Upgrade. Its new dial has dark hands, a cyan glass face, a shaded gold rim and three speed lines. The gold and blue colors come from the Speed Upgrade and Energy Output Module.
- Router Copier uses Mekanism's encoded Configuration Card (`configuration_card_encoded.png`) as its base. Its chip is replaced by a miniature Modular Router front with four red lights. The gold contacts come from the Modular Routers Override Card. The arrow was redrawn in teal.

The additional MIT texts are in `src/main/resources/META-INF/THIRD-PARTY-LICENSES/`. Upstream reference files are linked below.

- Direwolf20-MC/LaserIO · [modesensor.png](https://github.com/Direwolf20-MC/LaserIO/blob/4d278a6351a434d343fbf70d942baeeaf2607536/src/main/resources/assets/laserio/textures/gui/buttons/modesensor.png)
- Ellpeck/ActuallyAdditions · [lamp_yellow_on.png](https://github.com/Ellpeck/ActuallyAdditions/blob/a382ad1c02229046f5d5c68d305675de7b8bf05f/src/main/resources/assets/actuallyadditions/textures/block/lamp_yellow_on.png)
