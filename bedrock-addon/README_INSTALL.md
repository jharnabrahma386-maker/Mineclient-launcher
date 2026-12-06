# BlockCraft Builder Tools Add-on (Minecraft Bedrock 1.26.66)

## Contents
- `behavior_pack/` — `@minecraft/server` Script API engine for true 16×16 chunk borders (`floor(x/16)`, `floor(z/16)`), optional 64×64 (4×4 chunk) region grid (`floor(x/64)`, `floor(z/64)`), 1×1 block grid, 3D block selection (Pos 1 / Pos 2 / undo / redo / save / load), inclusive area measurements, 6 building presets, and Eco-Friendly low-end particle throttling.
- `resource_pack/` — Custom particle effects (`blockcraft:chunk_border`, `blockcraft:region_border`, `blockcraft:block_grid`, `blockcraft:selection_box`).
- `BlockCraft_Builder_Tools_1_26_66.mcaddon` — Ready-to-import archive bundling both packs with cross-dependencies.

## Android Installation (No Root Required)
1. In **BlockCraft Client → Add-on & World**, tap **Install / Import Add-on** (or **Save .mcaddon (Manual)** to save to your `Downloads` folder).
2. Choose **Minecraft** when Android asks which app should open the `.mcaddon` file.
3. Wait for both **Import Started** and **Successfully imported BlockCraft Builder Tools BP & RP** banners inside Minecraft Bedrock 1.26.66.
4. Confirm the status inside **BlockCraft Client → Check Add-on Status**.

## Activating in a Minecraft World (v1.26.66)
1. Edit or create a world → **Resource Packs** → Activate **BlockCraft Builder Tools RP (1.26.66)**.
2. Go to **Behavior Packs** → Activate **BlockCraft Builder Tools BP (1.26.66)** (note: activating behavior packs disables Xbox achievements in that world; on public servers the server owner must install behavior packs).
3. If prompted for Script API features, enable **Beta APIs** under **Experiments**.
4. Enter your world and use:
   - **Sneak + Use Compass**: Toggle 16×16 Chunk Borders.
   - **Sneak + Use Wooden Axe**: Set Pos 1. **Use Wooden Axe**: Set Pos 2.
   - Chat commands: `!bc help`, `!bc chunks`, `!bc region`, `!bc grid`, `!bc eco`, `!bc pos1`, `!bc pos2`, `!bc info`, `!bc preset house`, `!bc save mybase`, `!bc load mybase`, `!bc undo`, `!bc redo`, `!bc show`, `!bc hide`, `!bc clear`, `!bc reset`.

## In-Game Touch & Video Pairing (v1.26.66)
- **Touch Controls**: A standard Android overlay cannot directly hide Minecraft's internal touch buttons or inject clicks into Minecraft. Inside Minecraft **Settings → Touch**, select your preferred control scheme (D-Pad / Joystick) and adjust button size/opacity to pair cleanly with BlockCraft's circular HUD layout.
- **FPS / Low-End & YouTube Recording**: Inside Minecraft **Settings → Video**, set **Max Framerate** to Unlimited (or match your display Hz), **Render Distance** to 6–8 chunks on low-end devices, and turn **Fancy Graphics / Beautiful Skies / Smooth Lighting** OFF when playing busy multiplayer servers with resource packs.
