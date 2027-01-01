# SecurityCraft for PaperMC (Java, Modded, ViaVersion & Bedrock NetherNet)

A full server-side port of **Geforce132's SecurityCraft** mod built for **PaperMC (1.20.4 / 1.21+ / 26.x)** supporting:
- **Minecraft Bedrock Edition via GeyserMC + Floodgate (NetherNet WebRTC + HTTP/TCP Signaling)**
- **ViaVersion / ViaBackwards / ViaRewind** (1.8.x – 26.x Java clients)
- **Modded Java Clients** (Forge, NeoForge, Fabric, Quilt, JEI/REI/EMI) with **zero server-side Forge required**

---

### How to Access All 45 SecurityCraft Blocks & Tools
1. **Real Inventory & Hotbar (Auto-Synced):**
   - Every player receives the **SecurityCraft Manual** in hotbar slot 9 on join, PlugMan reload, and when switching to Creative Mode (`right-click` it to open the full catalog).
   - Middle-click any placed SecurityCraft block in Creative Mode for **Pick Block**.
2. **Interactive Catalog & 3x3 Recipe Viewer (`/sc`):**
   - Run `/sc` (or `/sc menu`) for the Java Chest GUI (with solid numbered Keypad buttons `0–9`) or native Bedrock Cumulus Form.
   - Run `/sc recipe <item>` (or **Right-Click** any item in `/sc`) to inspect the 3x3 crafting grid and craft directly from your inventory.
   - Run `/sc kit` or click **Add Category to Real Inv** / **Creative Starter Kit (9)** inside `/sc`.
3. **Crafting Table & Recipe Book (JEI / REI / EMI Ready):**
   - All 45 items are registered as standard `ShapedRecipe` / `ShapelessRecipe` entries so they appear in your **Recipe Book (`E`)** and **modded recipe viewers (JEI / REI / EMI)**.

---

### Strict Keypad-Locked, Keycard-Authenticated & Unbreakable Protection
- Placing a **Keypad**, **Keycard Reader**, or **Retinal Scanner** next to any door/trapdoor/gate — even on the doorframe beside it — **automatically locks it shut**.
- **Per-Player PIN & Lock Button**: Entering the right Keypad PIN unlocks and authorizes **only you** (plus anyone else who knows the code). Use the **🔒 Lock & Clear Whitelist** button inside the PIN screen at any time to wipe unlocked/whitelisted players and require re-entering the code!
- **Keycard Reader Authentication**: Crafted Keycards are **Unauthenticated** by default so thieves cannot craft one and walk in. The **Reader's Owner** must swipe a Keycard on the Reader once to authenticate/bind it to that Reader (Shift+Right-Click the Reader to Re-Key/Revoke old cards).
- **Unbreakable Doors, Blocks & Supports**: Protected doors, SecurityCraft blocks, and supporting blocks underneath/behind them cannot be broken in Survival or Creative (requires the owner with a **Universal Block Remover**), and are immune to TNT, pistons, fire, water/lava, and zombies.

### Cross-World View-Only CCTV System (Body Decoy)
- Place **Security Cameras** in any world (Overworld, Nether, End, custom worlds), right-click with a **Camera Monitor** or **CCTV Control Desk** (or run `/sc cctv`).
- **View-Only Teleport**: Entering CCTV leaves a **Body Decoy** at your base and attaches **only your camera view** to the Security Camera's lens facing outward—even across different worlds!
- Scroll your hotbar or **Left/Right-Click** to switch cameras, `/sc camname <label>` to name a camera, `/sc camnv` to toggle Night Vision, and **Sneak** to exit safely.

---

### Bedrock NetherNet Setup (GeyserMC Config)
Modern Bedrock clients replaced legacy RakNet with **NetherNet** (WebRTC UDP + HTTP/TCP signaling):
```yaml
bedrock:
  address: 0.0.0.0
  port: 19132
  transport: nethernet
signaling:
  mode: builtin # Open BOTH TCP and UDP port 19132, or use 'nxs'
```
Run `/sc status` in-game to inspect your detected client (`Bedrock NetherNet`, `ViaVersion`, or `Modded Forge/Fabric`) and active bridges.
