import fs from 'fs';
import path from 'path';
import zlib from 'zlib';
import JSZip from 'jszip';

const ROOT = process.cwd();
const PUBLIC_DIR = path.join(ROOT, 'public');
const RES_DIR = path.join(ROOT, 'SecurityCraft-Paper', 'src', 'main', 'resources');

// ============================================================================
// 1. Minimal, zero-dependency 32-bit RGBA PNG encoder using built-in zlib
// ============================================================================
const CRC_TABLE = (() => {
  const t = new Uint32Array(256);
  for (let n = 0; n < 256; n++) {
    let c = n;
    for (let k = 0; k < 8; k++) {
      c = (c & 1) ? (0xedb88320 ^ (c >>> 1)) : (c >>> 1);
    }
    t[n] = c >>> 0;
  }
  return t;
})();

function crc32(buf) {
  let c = 0xffffffff;
  for (let i = 0; i < buf.length; i++) {
    c = CRC_TABLE[(c ^ buf[i]) & 0xff] ^ (c >>> 8);
  }
  return (c ^ 0xffffffff) >>> 0;
}

function pngChunk(type, data) {
  const typeBuf = Buffer.from(type, 'ascii');
  const lenBuf = Buffer.alloc(4);
  lenBuf.writeUInt32BE(data.length, 0);
  const crcBuf = Buffer.alloc(4);
  crcBuf.writeUInt32BE(crc32(Buffer.concat([typeBuf, data])), 0);
  return Buffer.concat([lenBuf, typeBuf, data, crcBuf]);
}

function encodePng(width, height, rgba) {
  const raw = Buffer.alloc(height * (1 + width * 4));
  for (let y = 0; y < height; y++) {
    const rowStart = y * (1 + width * 4);
    raw[rowStart] = 0; // Filter type 0 (None)
    rgba.copy(raw, rowStart + 1, y * width * 4, (y + 1) * width * 4);
  }
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(width, 0);
  ihdr.writeUInt32BE(height, 4);
  ihdr[8] = 8; // bit depth
  ihdr[9] = 6; // RGBA
  ihdr[10] = 0;
  ihdr[11] = 0;
  ihdr[12] = 0;

  const idat = zlib.deflateSync(raw, { level: 9 });
  return Buffer.concat([
    Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]),
    pngChunk('IHDR', ihdr),
    pngChunk('IDAT', idat),
    pngChunk('IEND', Buffer.alloc(0)),
  ]);
}

// ============================================================================
// 2. Pixel Canvas Drawing Helpers (16x16 Forge-style SecurityCraft Pixel Art)
// ============================================================================
function hexToRgba(hex, alpha = 255) {
  const clean = hex.replace('#', '');
  const r = parseInt(clean.slice(0, 2), 16);
  const g = parseInt(clean.slice(2, 4), 16);
  const b = parseInt(clean.slice(4, 6), 16);
  return [r, g, b, alpha];
}

function createCanvas(w = 16, h = 16) {
  const buf = Buffer.alloc(w * h * 4, 0);
  const set = (x, y, color, a = 255) => {
    if (x < 0 || y < 0 || x >= w || y >= h) return;
    const [r, g, b, ca] = Array.isArray(color) ? color : hexToRgba(color, a);
    const idx = (y * w + x) * 4;
    buf[idx] = r;
    buf[idx + 1] = g;
    buf[idx + 2] = b;
    buf[idx + 3] = ca;
  };
  const rect = (x0, y0, rw, rh, color, a = 255) => {
    for (let dy = 0; dy < rh; dy++) {
      for (let dx = 0; dx < rw; dx++) {
        set(x0 + dx, y0 + dy, color, a);
      }
    }
  };
  const frame = (x0, y0, rw, rh, color, a = 255) => {
    for (let dx = 0; dx < rw; dx++) {
      set(x0 + dx, y0, color, a);
      set(x0 + dx, y0 + rh - 1, color, a);
    }
    for (let dy = 0; dy < rh; dy++) {
      set(x0, y0 + dy, color, a);
      set(x0 + rw - 1, y0 + dy, color, a);
    }
  };
  const drawArmorBlock = (baseHex, hiHex, shadowHex, rivetHex = '#1f2937') => {
    rect(0, 0, w, h, baseHex);
    frame(0, 0, w, h, shadowHex);
    for (let i = 1; i < w - 1; i++) {
      set(i, 1, hiHex);
      set(1, i, hiHex);
    }
    // Corner rivets
    set(2, 2, rivetHex); set(w - 3, 2, rivetHex);
    set(2, h - 3, rivetHex); set(w - 3, h - 3, rivetHex);
  };
  const drawKeycard = (body, stripe, darkEdge, chip = '#facc15', glow = '#38bdf8') => {
    rect(2, 4, 12, 8, body);
    frame(2, 4, 12, 8, darkEdge);
    rect(3, 5, 10, 2, stripe);
    rect(3, 8, 3, 2, chip);
    set(11, 9, glow);
    set(12, 9, glow);
  };
  return { buf, set, rect, frame, drawArmorBlock, drawKeycard, toPng: () => encodePng(w, h, buf) };
}

// Helper casing & block-part textures for placed SecurityCraft blocks
function buildSteelCasingPng() {
  const c = createCanvas(16, 16);
  c.drawArmorBlock('#64748b', '#94a3b8', '#334155', '#0f172a');
  c.rect(4, 4, 8, 8, '#475569');
  c.frame(4, 4, 8, 8, '#334155');
  return c.toPng();
}

function buildDoorUpperPng() {
  const c = createCanvas(16, 16);
  c.drawArmorBlock('#475569', '#94a3b8', '#1e293b', '#cbd5e1');
  c.rect(3, 3, 10, 9, '#0f172a');
  c.frame(3, 3, 10, 9, '#334155');
  c.rect(4, 4, 8, 7, '#0284c7'); // armored glass window
  c.rect(5, 5, 4, 3, '#7dd3fc');
  c.rect(11, 13, 3, 2, '#1e293b');
  return c.toPng();
}

function buildDoorLowerPng() {
  const c = createCanvas(16, 16);
  c.drawArmorBlock('#475569', '#94a3b8', '#1e293b', '#cbd5e1');
  c.rect(3, 2, 10, 11, '#334155');
  c.frame(3, 2, 10, 11, '#1e293b');
  c.rect(12, 1, 2, 3, '#22c55e'); // green digital lock pad
  c.set(12, 2, '#bbf7d0');
  c.rect(5, 5, 6, 5, '#475569');
  return c.toPng();
}

function buildLaserOnPng() {
  const c = createCanvas(16, 16);
  c.drawArmorBlock('#334155', '#64748b', '#0f172a');
  c.rect(3, 3, 10, 10, '#991b1b');
  c.rect(4, 4, 8, 8, '#ef4444');
  c.rect(6, 6, 4, 4, '#fecaca');
  return c.toPng();
}

function buildDetectorRailOnPng() {
  const c = createCanvas(16, 16);
  c.rect(2, 0, 2, 16, '#cbd5e1');
  c.rect(12, 0, 2, 16, '#cbd5e1');
  for (const y of [2, 6, 10, 14]) c.rect(1, y, 14, 2, '#78350f');
  c.rect(5, 5, 6, 6, '#ef4444');
  c.rect(6, 6, 4, 4, '#fde047');
  return c.toPng();
}

function buildBlastFurnaceOnPng() {
  const c = createCanvas(16, 16);
  c.drawArmorBlock('#475569', '#94a3b8', '#1e293b');
  c.rect(3, 3, 10, 4, '#1e293b');
  c.rect(4, 4, 4, 2, '#4ade80'); // unlocked green keypad
  c.rect(3, 9, 10, 5, '#9a3412');
  c.rect(4, 10, 8, 3, '#f97316');
  c.rect(5, 11, 6, 2, '#fde047');
  return c.toPng();
}

function buildSentrySidePng() {
  const c = createCanvas(16, 16);
  c.drawArmorBlock('#374151', '#6b7280', '#111827', '#cbd5e1');
  c.rect(0, 5, 16, 2, '#1f2937'); // turret rail band
  c.rect(4, 9, 8, 4, '#4b5563');
  c.set(6, 10, '#ef4444'); c.set(9, 10, '#22d3ee');
  return c.toPng();
}

function buildObserverBackPng(lit) {
  const c = createCanvas(16, 16);
  c.drawArmorBlock('#475569', '#94a3b8', '#0f172a');
  c.rect(5, 5, 6, 6, '#1e293b');
  c.rect(6, 6, 4, 4, lit ? '#22c55e' : '#ef4444');
  return c.toPng();
}

function buildTrappedChestEntityPng() {
  const c = createCanvas(64, 64);
  // Base steel-reinforced oak panels across standard chest UV atlas
  c.rect(0, 0, 64, 64, '#78350f');
  for (let x = 0; x < 64; x += 14) {
    c.frame(x, 0, 14, 19, '#475569');
    c.frame(x, 19, 14, 24, '#475569');
  }
  c.rect(0, 14, 64, 5, '#334155'); // armored lid rim
  c.rect(0, 19, 64, 2, '#1e293b'); // dark steel seam
  // Digital keypad latch UV region (0..5, 0..5)
  c.rect(0, 0, 6, 6, '#cbd5e1');
  c.rect(1, 1, 2, 2, '#22c55e');
  c.rect(1, 3, 2, 1, '#0f172a');
  return c.toPng();
}

function buildPackIconPng() {
  const c = createCanvas(64, 64);
  c.rect(0, 0, 64, 64, '#0b1120');
  c.frame(2, 2, 60, 60, '#06b6d4');
  c.frame(4, 4, 56, 56, '#1e293b');
  // Shield / Padlock silhouette
  c.rect(20, 12, 24, 6, '#94a3b8');
  c.rect(18, 16, 6, 14, '#94a3b8');
  c.rect(40, 16, 6, 14, '#94a3b8');
  c.rect(14, 28, 36, 26, '#334155');
  c.frame(14, 28, 36, 26, '#cbd5e1');
  c.rect(18, 32, 28, 18, '#1e293b');
  // Glowing cyan keyhole
  c.rect(28, 35, 8, 7, '#22d3ee');
  c.rect(30, 42, 4, 6, '#06b6d4');
  // Corner status dots
  c.rect(8, 8, 4, 4, '#22c55e');
  c.rect(52, 8, 4, 4, '#ef4444');
  return c.toPng();
}

// ============================================================================
// 3. Complete Catalog of All 45 SecurityCraft Items (matching SecurityItemType)
// ============================================================================
const ITEMS = [
  // ACCESS CONTROL
  {
    id: 'keypad', name: 'Security Keypad', material: 'polished_blackstone_button', cmd: 1001,
    modelType: 'generated', vanillaParent: 'minecraft:block/polished_blackstone_button_inventory',
    draw: (c) => {
      c.drawArmorBlock('#64748b', '#cbd5e1', '#1e293b');
      c.rect(3, 2, 10, 3, '#0f172a');
      c.rect(4, 3, 5, 1, '#22c55e'); // green screen
      c.set(11, 3, '#ef4444'); // red lock LED
      // 3x3 buttons
      for (let r = 0; r < 3; r++) {
        for (let col = 0; col < 3; col++) {
          c.rect(3 + col * 3, 6 + r * 3, 2, 2, (r === 2 && col === 2) ? '#22d3ee' : '#cbd5e1');
        }
      }
    }
  },
  {
    id: 'keycard_reader', name: 'Keycard Reader', material: 'chiseled_polished_blackstone', cmd: 1002,
    modelType: 'front_cube', vanillaParent: 'minecraft:block/chiseled_polished_blackstone',
    draw: (c) => {
      c.drawArmorBlock('#475569', '#94a3b8', '#1e293b');
      c.rect(4, 3, 3, 10, '#090d16'); // card swipe slot
      c.rect(5, 4, 1, 8, '#38bdf8');
      c.rect(9, 4, 3, 2, '#22c55e'); // green LED
      c.rect(9, 7, 3, 2, '#ef4444'); // red LED
      c.rect(9, 10, 3, 2, '#eab308'); // power LED
    }
  },
  {
    id: 'retinal_scanner', name: 'Retinal Scanner', material: 'observer', cmd: 1003,
    modelType: 'front_cube', vanillaParent: 'minecraft:block/observer',
    draw: (c) => {
      c.drawArmorBlock('#475569', '#94a3b8', '#0f172a');
      c.rect(3, 3, 10, 10, '#0f172a');
      c.frame(3, 3, 10, 10, '#64748b');
      c.rect(5, 5, 6, 6, '#0284c7'); // iris
      c.rect(6, 6, 4, 4, '#22d3ee');
      c.rect(7, 7, 2, 2, '#ef4444'); // red scan dot
    }
  },
  {
    id: 'password_chest', name: 'Password-Protected Chest', material: 'trapped_chest', cmd: 1004,
    modelType: 'front_cube', vanillaParent: 'minecraft:item/trapped_chest', isChest: 'trapped',
    draw: (c) => {
      c.drawArmorBlock('#78350f', '#b45309', '#451a03', '#cbd5e1');
      c.frame(0, 0, 16, 16, '#475569'); // steel border
      c.rect(1, 5, 14, 2, '#334155');
      c.rect(6, 5, 4, 5, '#cbd5e1'); // steel latch
      c.rect(7, 6, 2, 2, '#22c55e'); // keypad green LED
      c.set(7, 8, '#0f172a'); c.set(8, 8, '#0f172a');
    }
  },
  {
    id: 'password_furnace', name: 'Password-Protected Furnace', material: 'blast_furnace', cmd: 1005,
    modelType: 'front_cube', vanillaParent: 'minecraft:block/blast_furnace',
    draw: (c) => {
      c.drawArmorBlock('#475569', '#94a3b8', '#1e293b');
      c.rect(3, 3, 10, 4, '#1e293b');
      c.rect(4, 4, 4, 2, '#22d3ee'); // keypad lock badge
      c.rect(3, 9, 10, 5, '#090d16'); // hearth
      c.rect(4, 11, 8, 2, '#f97316');
      c.rect(5, 12, 6, 1, '#fde047');
    }
  },
  {
    id: 'username_logger', name: 'Username Logger', material: 'lectern', cmd: 1006,
    modelType: 'front_cube', vanillaParent: 'minecraft:block/lectern',
    draw: (c) => {
      c.drawArmorBlock('#475569', '#94a3b8', '#1e293b');
      c.rect(2, 2, 12, 9, '#052e16');
      c.frame(2, 2, 12, 9, '#166534');
      c.rect(4, 4, 7, 1, '#4ade80');
      c.rect(4, 6, 5, 1, '#22c55e');
      c.rect(4, 8, 8, 1, '#4ade80');
      c.rect(3, 12, 10, 2, '#334155');
    }
  },
  {
    id: 'inventory_scanner', name: 'Inventory Scanner', material: 'dropper', cmd: 1007,
    modelType: 'front_cube', vanillaParent: 'minecraft:block/dropper',
    draw: (c) => {
      c.drawArmorBlock('#334155', '#64748b', '#0f172a');
      c.rect(3, 3, 10, 10, '#090d16');
      for (let y = 4; y <= 11; y += 2) c.rect(4, y, 8, 1, '#06b6d4');
      c.rect(6, 6, 4, 4, '#ef4444'); // alert laser core
    }
  },

  // DEFENSE & SURVEILLANCE
  {
    id: 'laser_block', name: 'Laser Block', material: 'redstone_lamp', cmd: 1010,
    modelType: 'cube_all', vanillaParent: 'minecraft:block/redstone_lamp',
    draw: (c) => {
      c.drawArmorBlock('#334155', '#64748b', '#0f172a');
      c.rect(4, 4, 8, 8, '#7f1d1d');
      c.rect(5, 5, 6, 6, '#dc2626');
      c.rect(6, 6, 4, 4, '#fca5a5');
    }
  },
  {
    id: 'security_camera', name: 'Security Camera', material: 'dispenser', cmd: 1011,
    modelType: 'front_cube', vanillaParent: 'minecraft:block/dispenser',
    draw: (c) => {
      c.drawArmorBlock('#334155', '#64748b', '#0f172a');
      c.rect(3, 4, 10, 8, '#1e293b');
      c.rect(5, 5, 6, 6, '#0284c7'); // camera glass lens
      c.rect(6, 6, 3, 3, '#38bdf8');
      c.set(7, 7, '#e0f2fe');
      c.set(12, 4, '#ef4444'); // REC light
    }
  },
  {
    id: 'cctv_monitor', name: 'CCTV Control Desk', material: 'cartography_table', cmd: 1018,
    modelType: 'front_cube', vanillaParent: 'minecraft:block/cartography_table',
    draw: (c) => {
      c.drawArmorBlock('#334155', '#64748b', '#0f172a');
      c.rect(2, 2, 5, 5, '#0f766e'); c.set(3, 3, '#2dd4bf');
      c.rect(9, 2, 5, 5, '#0f766e'); c.set(10, 3, '#2dd4bf');
      c.rect(2, 9, 5, 5, '#0f766e'); c.set(3, 10, '#22c55e');
      c.rect(9, 9, 5, 5, '#0f766e'); c.set(10, 10, '#ef4444');
    }
  },
  {
    id: 'alarm', name: 'Security Alarm', material: 'bell', cmd: 1012,
    modelType: 'generated', vanillaParent: 'minecraft:item/bell',
    draw: (c) => {
      c.rect(3, 12, 10, 3, '#475569');
      c.frame(3, 12, 10, 3, '#1e293b');
      c.rect(4, 4, 8, 8, '#dc2626');
      c.rect(5, 3, 6, 1, '#ef4444');
      c.rect(6, 5, 3, 4, '#fca5a5'); // strobe highlight
      c.set(2, 6, '#f87171'); c.set(13, 6, '#f87171');
    }
  },
  {
    id: 'sentry', name: 'Automated Sentry Turret', material: 'piston', cmd: 1013,
    modelType: 'front_cube', vanillaParent: 'minecraft:block/piston_inventory',
    draw: (c) => {
      c.drawArmorBlock('#374151', '#6b7280', '#111827');
      c.rect(3, 3, 10, 10, '#1f2937');
      // Twin gun barrels + red targeting optic
      c.rect(4, 5, 3, 3, '#030712'); c.set(5, 6, '#9ca3af');
      c.rect(9, 5, 3, 3, '#030712'); c.set(10, 6, '#9ca3af');
      c.rect(6, 10, 4, 2, '#dc2626'); // laser sensor
      c.set(7, 10, '#fca5a5');
    }
  },
  {
    id: 'trophy_system', name: 'Trophy System', material: 'lodestone', cmd: 1014,
    modelType: 'cube_all', vanillaParent: 'minecraft:block/lodestone',
    draw: (c) => {
      c.drawArmorBlock('#3f6212', '#65a30d', '#1a2e05', '#eab308');
      c.rect(4, 4, 8, 8, '#1e293b');
      c.rect(5, 5, 6, 6, '#0ea5e9');
      c.rect(7, 3, 2, 10, '#eab308');
      c.rect(3, 7, 10, 2, '#eab308');
    }
  },
  {
    id: 'cage_trap', name: 'Cage Trap', material: 'iron_bars', cmd: 1015,
    modelType: 'generated', vanillaParent: 'minecraft:block/iron_bars',
    draw: (c) => {
      c.rect(1, 11, 14, 4, '#475569');
      c.rect(2, 12, 2, 2, '#eab308'); c.rect(6, 12, 2, 2, '#eab308'); c.rect(10, 12, 2, 2, '#eab308');
      for (const x of [3, 7, 11]) c.rect(x, 2, 2, 9, '#94a3b8');
      c.rect(2, 4, 12, 2, '#64748b');
      c.rect(6, 8, 4, 3, '#ef4444');
    }
  },
  {
    id: 'fake_water', name: 'Harming Fake Water', material: 'light_blue_terracotta', cmd: 1016,
    modelType: 'cube_all', vanillaParent: 'minecraft:block/light_blue_terracotta',
    draw: (c) => {
      c.rect(0, 0, 16, 16, '#0284c7');
      for (let y = 0; y < 16; y += 3) {
        c.rect((y % 6), y, 8, 2, '#38bdf8');
      }
      c.frame(0, 0, 16, 16, '#7dd3fc');
      c.set(1, 1, '#ef4444'); c.set(14, 1, '#ef4444'); // subtle danger indicator
    }
  },
  {
    id: 'fake_lava', name: 'Healing Fake Lava', material: 'orange_terracotta', cmd: 1017,
    modelType: 'cube_all', vanillaParent: 'minecraft:block/orange_terracotta',
    draw: (c) => {
      c.rect(0, 0, 16, 16, '#ea580c');
      c.rect(2, 2, 5, 4, '#facc15');
      c.rect(9, 8, 5, 5, '#facc15');
      c.rect(4, 10, 4, 4, '#fde047');
      c.frame(0, 0, 16, 16, '#9a3412');
      c.set(1, 1, '#22c55e'); c.set(14, 1, '#22c55e');
    }
  },

  // MINES & EXPLOSIVES
  {
    id: 'landmine', name: 'Landmine', material: 'heavy_weighted_pressure_plate', cmd: 1020,
    modelType: 'generated', vanillaParent: 'minecraft:block/heavy_weighted_pressure_plate',
    draw: (c) => {
      c.rect(3, 6, 10, 6, '#3f6212');
      c.rect(2, 8, 12, 3, '#365314');
      c.frame(3, 6, 10, 6, '#1a2e05');
      c.rect(6, 7, 4, 3, '#ef4444'); // red pressure cap
      c.set(7, 8, '#fca5a5');
    }
  },
  {
    id: 'bouncing_betty', name: 'Bouncing Betty', material: 'light_weighted_pressure_plate', cmd: 1021,
    modelType: 'generated', vanillaParent: 'minecraft:block/light_weighted_pressure_plate',
    draw: (c) => {
      c.rect(4, 7, 8, 7, '#4d7c0f');
      c.frame(4, 7, 8, 7, '#1a2e05');
      c.rect(7, 3, 2, 4, '#eab308');
      c.set(5, 3, '#facc15'); c.set(10, 3, '#facc15');
      c.rect(6, 9, 4, 2, '#ef4444');
    }
  },
  {
    id: 'claymore', name: 'Claymore Mine', material: 'tripwire_hook', cmd: 1022,
    modelType: 'generated', vanillaParent: 'minecraft:block/tripwire_hook',
    draw: (c) => {
      c.rect(3, 5, 10, 6, '#365314');
      c.frame(3, 5, 10, 6, '#1a2e05');
      c.rect(4, 6, 8, 2, '#4d7c0f');
      c.rect(5, 11, 2, 3, '#64748b'); // tripod legs
      c.rect(9, 11, 2, 3, '#64748b');
      c.set(5, 7, '#ef4444'); c.set(10, 7, '#ef4444');
    }
  },
  {
    id: 'track_mine', name: 'Track Mine', material: 'detector_rail', cmd: 1023,
    modelType: 'generated', vanillaParent: 'minecraft:block/detector_rail',
    draw: (c) => {
      c.rect(2, 0, 2, 16, '#94a3b8');
      c.rect(12, 0, 2, 16, '#94a3b8');
      for (const y of [2, 6, 10, 14]) c.rect(1, y, 14, 2, '#78350f');
      c.rect(5, 5, 6, 6, '#dc2626');
      c.rect(6, 6, 4, 4, '#fca5a5');
    }
  },
  {
    id: 'chest_mine', name: 'Trap Chest Mine', material: 'chest', cmd: 1024,
    modelType: 'front_cube', vanillaParent: 'minecraft:item/chest', isChest: 'normal',
    draw: (c) => {
      c.drawArmorBlock('#a16207', '#ca8a04', '#713f12', '#451a03');
      c.rect(1, 5, 14, 2, '#422006');
      c.rect(6, 5, 4, 4, '#cbd5e1');
      c.rect(11, 2, 3, 3, '#dc2626'); // explosive warning fuse
      c.set(12, 1, '#fde047');
    }
  },
  {
    id: 'furnace_mine', name: 'Trap Furnace Mine', material: 'furnace', cmd: 1025,
    modelType: 'front_cube', vanillaParent: 'minecraft:block/furnace',
    draw: (c) => {
      c.drawArmorBlock('#6b7280', '#9ca3af', '#374151');
      c.rect(4, 3, 8, 4, '#111827');
      c.rect(4, 9, 8, 5, '#dc2626'); // TNT glow inside
      c.rect(6, 10, 4, 3, '#facc15');
    }
  },
  {
    id: 'ims', name: 'I.M.S. (Intelligent Munitions)', material: 'obsidian', cmd: 1026,
    modelType: 'front_cube', vanillaParent: 'minecraft:block/obsidian',
    draw: (c) => {
      c.drawArmorBlock('#1e1b4b', '#312e81', '#090d16');
      c.rect(3, 3, 4, 4, '#ef4444'); c.set(4, 4, '#fde047');
      c.rect(9, 3, 4, 4, '#ef4444'); c.set(10, 4, '#fde047');
      c.rect(3, 9, 4, 4, '#ef4444'); c.set(4, 10, '#fde047');
      c.rect(9, 9, 4, 4, '#ef4444'); c.set(10, 10, '#fde047');
    }
  },

  // REINFORCED BLOCKS & DOORS
  {
    id: 'reinforced_door', name: 'Reinforced Iron Door', material: 'iron_door', cmd: 1030,
    modelType: 'generated', vanillaParent: 'minecraft:item/iron_door',
    draw: (c) => {
      c.rect(4, 1, 8, 14, '#475569');
      c.frame(4, 1, 8, 14, '#1e293b');
      c.rect(5, 3, 6, 4, '#0ea5e9'); // reinforced viewport
      c.rect(6, 4, 4, 2, '#7dd3fc');
      c.rect(5, 8, 6, 6, '#334155');
      c.set(10, 9, '#22c55e'); // green lock pad
    }
  },
  {
    id: 'reinforced_trapdoor', name: 'Reinforced Iron Trapdoor', material: 'iron_trapdoor', cmd: 1031,
    modelType: 'cube_all', vanillaParent: 'minecraft:block/iron_trapdoor_bottom',
    draw: (c) => {
      c.drawArmorBlock('#475569', '#94a3b8', '#0f172a', '#cbd5e1');
      c.rect(4, 4, 8, 8, '#1e293b');
      c.rect(6, 6, 4, 4, '#334155');
    }
  },
  {
    id: 'reinforced_stone', name: 'Reinforced Stone', material: 'stone_bricks', cmd: 1032,
    modelType: 'cube_all', vanillaParent: 'minecraft:block/stone_bricks',
    draw: (c) => {
      c.rect(0, 0, 16, 16, '#64748b');
      c.rect(0, 7, 16, 1, '#334155');
      c.rect(7, 0, 1, 8, '#334155');
      c.rect(3, 8, 1, 8, '#334155');
      c.frame(0, 0, 16, 16, '#1e293b'); // armored steel frame
      c.set(2, 2, '#94a3b8'); c.set(13, 2, '#94a3b8');
      c.set(2, 13, '#94a3b8'); c.set(13, 13, '#94a3b8');
    }
  },
  {
    id: 'reinforced_obsidian', name: 'Reinforced Obsidian', material: 'crying_obsidian', cmd: 1033,
    modelType: 'cube_all', vanillaParent: 'minecraft:block/crying_obsidian',
    draw: (c) => {
      c.drawArmorBlock('#1e1b4b', '#4c1d95', '#090d16', '#94a3b8');
      c.rect(4, 4, 8, 8, '#3b0764');
      c.set(6, 6, '#a855f7'); c.set(9, 10, '#a855f7');
    }
  },
  {
    id: 'reinforced_deepslate', name: 'Reinforced Deepslate', material: 'reinforced_deepslate', cmd: 1034,
    modelType: 'cube_all', vanillaParent: 'minecraft:block/reinforced_deepslate',
    draw: (c) => {
      c.drawArmorBlock('#27272a', '#52525b', '#09090b', '#a1a1aa');
      c.rect(4, 4, 8, 8, '#18181b');
      c.frame(4, 4, 8, 8, '#3f3f46');
    }
  },
  {
    id: 'reinforced_glass', name: 'Reinforced Glass', material: 'tinted_glass', cmd: 1035,
    modelType: 'cube_all', vanillaParent: 'minecraft:block/tinted_glass',
    draw: (c) => {
      c.rect(0, 0, 16, 16, '#0f172a', 190);
      c.frame(0, 0, 16, 16, '#475569', 255);
      c.frame(1, 1, 14, 14, '#94a3b8', 255);
      c.set(3, 3, '#bae6fd', 240); c.set(4, 3, '#bae6fd', 240);
      c.set(3, 4, '#bae6fd', 240);
    }
  },
  {
    id: 'reinforced_iron_bars', name: 'Reinforced Iron Bars', material: 'iron_bars', cmd: 1036,
    modelType: 'generated', vanillaParent: 'minecraft:block/iron_bars',
    draw: (c) => {
      c.rect(1, 1, 14, 2, '#334155');
      c.rect(1, 13, 14, 2, '#334155');
      for (const x of [3, 7, 11]) {
        c.rect(x, 1, 2, 14, '#64748b');
        c.set(x, 3, '#cbd5e1');
        c.set(x, 11, '#cbd5e1');
      }
    }
  },

  // KEYCARDS (LV1 - LV5)
  {
    id: 'keycard_1', name: 'Keycard (Level 1)', material: 'paper', cmd: 1041,
    modelType: 'generated', vanillaParent: 'minecraft:item/paper',
    draw: (c) => c.drawKeycard('#e2e8f0', '#38bdf8', '#475569', '#facc15', '#22c55e')
  },
  {
    id: 'keycard_2', name: 'Keycard (Level 2)', material: 'paper', cmd: 1042,
    modelType: 'generated', vanillaParent: 'minecraft:item/paper',
    draw: (c) => c.drawKeycard('#fde047', '#ca8a04', '#713f12', '#ffffff', '#22c55e')
  },
  {
    id: 'keycard_3', name: 'Keycard (Level 3)', material: 'paper', cmd: 1043,
    modelType: 'generated', vanillaParent: 'minecraft:item/paper',
    draw: (c) => c.drawKeycard('#22d3ee', '#0369a1', '#0c4a6e', '#facc15', '#4ade80')
  },
  {
    id: 'keycard_4', name: 'Keycard (Level 4)', material: 'paper', cmd: 1044,
    modelType: 'generated', vanillaParent: 'minecraft:item/paper',
    draw: (c) => c.drawKeycard('#a855f7', '#4ade80', '#3b0764', '#facc15', '#22d3ee')
  },
  {
    id: 'keycard_5', name: 'Keycard (Level 5)', material: 'paper', cmd: 1045,
    modelType: 'generated', vanillaParent: 'minecraft:item/paper',
    draw: (c) => c.drawKeycard('#1e293b', '#dc2626', '#090d16', '#facc15', '#38bdf8')
  },

  // TOOLS & GADGETS
  {
    id: 'remover', name: 'Universal Block Remover', material: 'shears', cmd: 1050,
    modelType: 'handheld', vanillaParent: 'minecraft:item/shears',
    draw: (c) => {
      // Diagonal tech wrench/remover
      for (let i = 2; i < 12; i++) {
        c.set(i, 15 - i, '#06b6d4');
        c.set(i + 1, 15 - i, '#0e7490');
      }
      c.rect(9, 2, 5, 5, '#cbd5e1');
      c.rect(11, 3, 2, 2, '#0f172a'); // wrench jaw cutout
      c.rect(2, 11, 3, 3, '#ef4444');
    }
  },
  {
    id: 'reinforcer', name: 'Universal Block Reinforcer', material: 'iron_axe', cmd: 1051,
    modelType: 'handheld', vanillaParent: 'minecraft:item/iron_axe',
    draw: (c) => {
      for (let i = 2; i < 12; i++) {
        c.set(i, 15 - i, '#475569');
        c.set(i + 1, 15 - i, '#1e293b');
      }
      c.rect(8, 2, 6, 5, '#cbd5e1');
      c.rect(10, 3, 3, 3, '#38bdf8');
      c.rect(7, 4, 2, 4, '#94a3b8');
    }
  },
  {
    id: 'key_changer', name: 'Universal Key Changer', material: 'name_tag', cmd: 1052,
    modelType: 'generated', vanillaParent: 'minecraft:item/name_tag',
    draw: (c) => {
      c.rect(2, 5, 7, 6, '#eab308');
      c.frame(2, 5, 7, 6, '#854d0e');
      c.rect(4, 7, 2, 2, '#0f172a');
      c.rect(9, 7, 5, 2, '#cbd5e1');
      c.rect(11, 9, 1, 2, '#cbd5e1');
      c.rect(13, 9, 1, 2, '#cbd5e1');
    }
  },
  {
    id: 'codebreaker', name: 'Codebreaker', material: 'comparator', cmd: 1053,
    modelType: 'generated', vanillaParent: 'minecraft:item/comparator',
    draw: (c) => {
      c.rect(4, 3, 8, 11, '#1e293b');
      c.frame(4, 3, 8, 11, '#475569');
      c.rect(10, 1, 1, 3, '#94a3b8'); // antenna
      c.rect(5, 4, 6, 4, '#052e16');
      c.rect(6, 5, 4, 2, '#4ade80'); // hacking screen
      c.set(6, 9, '#cbd5e1'); c.set(9, 9, '#cbd5e1');
      c.set(6, 11, '#22d3ee'); c.set(9, 11, '#ef4444');
    }
  },
  {
    id: 'wire_cutters', name: 'Wire Cutters', material: 'shears', cmd: 1054,
    modelType: 'handheld', vanillaParent: 'minecraft:item/shears',
    draw: (c) => {
      c.rect(4, 2, 2, 5, '#cbd5e1');
      c.rect(10, 2, 2, 5, '#cbd5e1');
      c.rect(6, 6, 4, 3, '#64748b');
      c.rect(4, 9, 2, 5, '#dc2626');
      c.rect(10, 9, 2, 5, '#dc2626');
    }
  },
  {
    id: 'camera_monitor', name: 'Camera Monitor', material: 'spyglass', cmd: 1055,
    modelType: 'generated', vanillaParent: 'minecraft:item/spyglass',
    draw: (c) => {
      c.rect(2, 4, 12, 9, '#334155');
      c.frame(2, 4, 12, 9, '#0f172a');
      c.rect(12, 1, 1, 3, '#94a3b8');
      c.rect(3, 5, 10, 6, '#0f766e');
      c.rect(5, 7, 6, 2, '#2dd4bf'); // crosshair
      c.set(12, 11, '#ef4444'); // REC dot
    }
  },
  {
    id: 'mrat', name: 'Mine Remote Access Tool', material: 'recovery_compass', cmd: 1056,
    modelType: 'generated', vanillaParent: 'minecraft:item/recovery_compass_16', isCompass: 'recovery',
    draw: (c) => {
      c.rect(4, 4, 8, 10, '#475569');
      c.frame(4, 4, 8, 10, '#1e293b');
      c.rect(7, 1, 2, 3, '#ef4444'); // red transmitter antenna
      c.rect(5, 5, 6, 3, '#0f172a');
      c.set(6, 6, '#ef4444'); c.set(9, 6, '#22c55e');
      c.rect(6, 10, 4, 2, '#dc2626'); // fire button
    }
  },
  {
    id: 'portable_radar', name: 'Portable Radar', material: 'clock', cmd: 1057,
    modelType: 'generated', vanillaParent: 'minecraft:item/clock_00', isClock: true,
    draw: (c) => {
      c.rect(3, 3, 10, 10, '#334155');
      c.frame(3, 3, 10, 10, '#94a3b8');
      c.rect(4, 4, 8, 8, '#052e16');
      c.rect(7, 4, 1, 4, '#4ade80'); // sweep needle
      c.rect(8, 7, 3, 1, '#22c55e');
      c.set(5, 6, '#ef4444'); // target blip
      c.set(10, 9, '#facc15');
    }
  },
  {
    id: 'taser', name: 'Taser', material: 'blaze_rod', cmd: 1058,
    modelType: 'handheld', vanillaParent: 'minecraft:item/blaze_rod',
    draw: (c) => {
      c.rect(3, 6, 8, 4, '#eab308');
      c.frame(3, 6, 8, 4, '#1e293b');
      c.rect(3, 10, 3, 4, '#1e293b'); // grip
      c.rect(11, 6, 3, 1, '#38bdf8'); // electric prongs
      c.rect(11, 9, 3, 1, '#38bdf8');
      c.set(14, 7, '#bae6fd'); c.set(14, 8, '#bae6fd');
    }
  },
  {
    id: 'manual', name: 'SecurityCraft Manual', material: 'written_book', cmd: 1059,
    modelType: 'generated', vanillaParent: 'minecraft:item/written_book',
    draw: (c) => {
      c.rect(3, 2, 10, 12, '#334155');
      c.frame(3, 2, 10, 12, '#0f172a');
      c.rect(4, 3, 2, 10, '#06b6d4'); // cyan spine
      c.rect(7, 5, 4, 5, '#eab308'); // padlock emblem
      c.set(8, 7, '#0f172a');
    }
  }
];

// ============================================================================
// 4. 3D Block & Device Models (for Java Inventory + In-World ItemDisplay)
// ============================================================================
const CUBE_DISPLAY = {
  gui: { rotation: [30, 225, 0], translation: [0, 0, 0], scale: [0.625, 0.625, 0.625] },
  ground: { rotation: [0, 0, 0], translation: [0, 3, 0], scale: [0.25, 0.25, 0.25] },
  fixed: { rotation: [0, 0, 0], translation: [0, 0, 0], scale: [0.5, 0.5, 0.5] },
  thirdperson_righthand: { rotation: [75, 45, 0], translation: [0, 2.5, 0], scale: [0.375, 0.375, 0.375] },
  firstperson_righthand: { rotation: [0, 45, 0], translation: [0, 0, 0], scale: [0.4, 0.4, 0.4] }
};

function buildCustom3DModel(item) {
  const tex = `securitycraft:item/${item.id}`;
  const casing = 'securitycraft:item/steel_casing';

  if (item.id === 'sentry') {
    // Sleek 3D Sentry Turret in inventory & hand
    return {
      textures: { particle: casing, body: casing, front: tex },
      display: CUBE_DISPLAY,
      elements: [
        {
          from: [1, 1, 2], to: [15, 15, 16],
          faces: {
            north: { texture: '#front' }, south: { texture: '#body' },
            east: { texture: '#body' }, west: { texture: '#body' },
            up: { texture: '#body' }, down: { texture: '#body' }
          }
        },
        {
          from: [4, 8.5, 0], to: [6.5, 11, 2],
          faces: {
            north: { texture: '#front' }, south: { texture: '#body' },
            east: { texture: '#body' }, west: { texture: '#body' },
            up: { texture: '#body' }, down: { texture: '#body' }
          }
        },
        {
          from: [9.5, 8.5, 0], to: [12, 11, 2],
          faces: {
            north: { texture: '#front' }, south: { texture: '#body' },
            east: { texture: '#body' }, west: { texture: '#body' },
            up: { texture: '#body' }, down: { texture: '#body' }
          }
        }
      ]
    };
  }

  return null;
}

// ============================================================================
// 5. Generate Java + ViaVersion Pack & Bedrock .mcpack + Geyser Mappings
// ============================================================================
async function main() {
  fs.mkdirSync(PUBLIC_DIR, { recursive: true });
  fs.mkdirSync(RES_DIR, { recursive: true });

  const javaZip = new JSZip();
  const bedrockZip = new JSZip();
  const bundleZip = new JSZip();

  const packIcon = buildPackIconPng();
  const casingPng = buildSteelCasingPng();

  // ---- JAVA PACK HEADER ----
  javaZip.file('pack.mcmeta', JSON.stringify({
    pack: {
      pack_format: 34,
      supported_formats: { min_inclusive: 15, max_inclusive: 99 },
      description: '§bSecurityCraft §fForge-Style Pack §7(Blocks & Items • Java/ViaVer)'
    }
  }, null, 2));
  javaZip.file('pack.png', packIcon);
  javaZip.file('assets/securitycraft/textures/item/steel_casing.png', casingPng);

  // ---- BEDROCK PACK HEADER ----
  bedrockZip.file('manifest.json', JSON.stringify({
    format_version: 2,
    header: {
      name: 'SecurityCraft Forge-Style Pack (Bedrock)',
      description: 'Forge-style SecurityCraft item & placed block textures for Bedrock & GeyserMC.',
      uuid: 'a91f4c12-8b73-4f2d-9c18-202600000001',
      version: [2, 1, 0],
      min_engine_version: [1, 20, 0]
    },
    modules: [
      {
        type: 'resources',
        uuid: 'a91f4c12-8b73-4f2d-9c18-202600000002',
        version: [2, 1, 0]
      }
    ]
  }, null, 2));
  bedrockZip.file('pack_icon.png', packIcon);
  bedrockZip.file('textures/blocks/securitycraft_casing.png', casingPng);

  const bedrockTextureData = {};
  const bedrockTextureList = ['textures/blocks/securitycraft_casing'];
  const geyserMappingsItems = {};
  const byMaterial = new Map();
  const pngById = new Map();

  for (const item of ITEMS) {
    const c = createCanvas(16, 16);
    item.draw(c);
    const png = c.toPng();
    pngById.set(item.id, png);

    // 1. Java texture + 3D/item model
    javaZip.file(`assets/securitycraft/textures/item/${item.id}.png`, png);

    let modelJson = buildCustom3DModel(item);
    if (!modelJson) {
      if (item.modelType === 'cube_all') {
        modelJson = {
          parent: 'minecraft:block/cube_all',
          textures: { all: `securitycraft:item/${item.id}` }
        };
      } else if (item.modelType === 'front_cube') {
        modelJson = {
          parent: 'minecraft:block/orientable',
          textures: {
            top: 'securitycraft:item/steel_casing',
            side: 'securitycraft:item/steel_casing',
            front: `securitycraft:item/${item.id}`
          }
        };
      } else if (item.modelType === 'handheld') {
        modelJson = {
          parent: 'minecraft:item/handheld',
          textures: { layer0: `securitycraft:item/${item.id}` }
        };
      } else {
        modelJson = {
          parent: 'minecraft:item/generated',
          textures: { layer0: `securitycraft:item/${item.id}` }
        };
      }
    }
    javaZip.file(`assets/securitycraft/models/item/${item.id}.json`, JSON.stringify(modelJson, null, 2));

    // 2. Bedrock texture + Geyser custom item mapping entry
    const brIcon = `sc_${item.id}`;
    bedrockZip.file(`textures/items/${brIcon}.png`, png);
    bedrockTextureData[brIcon] = { textures: `textures/items/${brIcon}` };
    bedrockTextureList.push(`textures/items/${brIcon}`);

    const mcMat = `minecraft:${item.material}`;
    if (!geyserMappingsItems[mcMat]) geyserMappingsItems[mcMat] = [];
    geyserMappingsItems[mcMat].push({
      name: brIcon,
      allow_offhand: true,
      display_name: item.name,
      custom_model_data: item.cmd,
      icon: brIcon
    });

    if (!byMaterial.has(item.material)) byMaterial.set(item.material, []);
    byMaterial.get(item.material).push(item);
  }

  // ---- DIRECT PLACED-BLOCK TEXTURES & TARGETED BLOCK MODELS (JAVA + BEDROCK) ----
  const doorUpperPng = buildDoorUpperPng();
  const doorLowerPng = buildDoorLowerPng();
  const laserOnPng = buildLaserOnPng();
  const detectorRailOnPng = buildDetectorRailOnPng();
  const blastFurnaceOnPng = buildBlastFurnaceOnPng();
  const sentrySidePng = buildSentrySidePng();
  const observerBackPng = buildObserverBackPng(false);
  const observerBackOnPng = buildObserverBackPng(true);
  const trappedChestEntityPng = buildTrappedChestEntityPng();

  // SecurityCraft namespace block textures (for targeted vanilla block models so unrelated vanilla blocks stay untouched)
  javaZip.file('assets/securitycraft/textures/block/steel_casing.png', casingPng);
  javaZip.file('assets/securitycraft/textures/block/keypad.png', pngById.get('keypad'));
  javaZip.file('assets/securitycraft/textures/block/landmine.png', pngById.get('landmine'));
  javaZip.file('assets/securitycraft/textures/block/bouncing_betty.png', pngById.get('bouncing_betty'));

  // Java direct placed-block textures (assets/minecraft/textures/block/*.png)
  const javaBlockTextures = {
    'assets/minecraft/textures/block/chiseled_polished_blackstone': pngById.get('keycard_reader'),
    'assets/minecraft/textures/block/observer_front': pngById.get('retinal_scanner'),
    'assets/minecraft/textures/block/observer_side': casingPng,
    'assets/minecraft/textures/block/observer_top': casingPng,
    'assets/minecraft/textures/block/observer_back': observerBackPng,
    'assets/minecraft/textures/block/observer_back_on': observerBackOnPng,
    'assets/minecraft/textures/block/piston_top': pngById.get('sentry'),
    'assets/minecraft/textures/block/piston_top_normal': pngById.get('sentry'),
    'assets/minecraft/textures/block/piston_side': sentrySidePng,
    'assets/minecraft/textures/block/piston_bottom': casingPng,
    'assets/minecraft/textures/block/piston_inner': casingPng,
    'assets/minecraft/textures/block/redstone_lamp': pngById.get('laser_block'),
    'assets/minecraft/textures/block/redstone_lamp_on': laserOnPng,
    'assets/minecraft/textures/block/dispenser_front': pngById.get('security_camera'),
    'assets/minecraft/textures/block/dispenser_front_vertical': pngById.get('security_camera'),
    'assets/minecraft/textures/block/dropper_front': pngById.get('inventory_scanner'),
    'assets/minecraft/textures/block/dropper_front_vertical': pngById.get('inventory_scanner'),
    'assets/minecraft/textures/block/blast_furnace_front': pngById.get('password_furnace'),
    'assets/minecraft/textures/block/blast_furnace_front_on': blastFurnaceOnPng,
    'assets/minecraft/textures/block/blast_furnace_side': casingPng,
    'assets/minecraft/textures/block/blast_furnace_top': casingPng,
    'assets/minecraft/textures/block/lectern_front': pngById.get('username_logger'),
    'assets/minecraft/textures/block/lectern_top': pngById.get('username_logger'),
    'assets/minecraft/textures/block/lectern_sides': casingPng,
    'assets/minecraft/textures/block/lectern_base': casingPng,
    'assets/minecraft/textures/block/cartography_table_side1': pngById.get('cctv_monitor'),
    'assets/minecraft/textures/block/cartography_table_side2': casingPng,
    'assets/minecraft/textures/block/cartography_table_side3': casingPng,
    'assets/minecraft/textures/block/cartography_table_top': casingPng,
    'assets/minecraft/textures/block/lodestone_side': pngById.get('trophy_system'),
    'assets/minecraft/textures/block/lodestone_top': pngById.get('trophy_system'),
    'assets/minecraft/textures/block/iron_door_top': doorUpperPng,
    'assets/minecraft/textures/block/iron_door_bottom': doorLowerPng,
    'assets/minecraft/textures/block/iron_trapdoor': pngById.get('reinforced_trapdoor'),
    'assets/minecraft/textures/block/iron_bars': pngById.get('reinforced_iron_bars'),
    'assets/minecraft/textures/block/reinforced_deepslate_side': pngById.get('reinforced_deepslate'),
    'assets/minecraft/textures/block/reinforced_deepslate_top': pngById.get('reinforced_deepslate'),
    'assets/minecraft/textures/block/reinforced_deepslate_bottom': pngById.get('reinforced_deepslate'),
    'assets/minecraft/textures/block/tinted_glass': pngById.get('reinforced_glass'),
    'assets/minecraft/textures/block/crying_obsidian': pngById.get('reinforced_obsidian'),
    'assets/minecraft/textures/block/detector_rail': pngById.get('track_mine'),
    'assets/minecraft/textures/block/detector_rail_on': detectorRailOnPng,
    'assets/minecraft/textures/block/tripwire_hook': pngById.get('claymore'),
    'assets/minecraft/textures/block/light_blue_terracotta': pngById.get('fake_water'),
    'assets/minecraft/textures/block/orange_terracotta': pngById.get('fake_lava'),
    'assets/minecraft/textures/entity/chest/trapped': trappedChestEntityPng
  };
  for (const [texPath, pngBuf] of Object.entries(javaBlockTextures)) {
    if (pngBuf) {
      javaZip.file(`${texPath}.png`, pngBuf);
    }
  }

  // Targeted Java block model overrides (re-skins ONLY the specific block without altering Iron/Gold/Blackstone/Furnace)
  const javaBlockModels = {
    'polished_blackstone_button': { parent: 'minecraft:block/button', textures: { texture: 'securitycraft:block/keypad' } },
    'polished_blackstone_button_pressed': { parent: 'minecraft:block/button_pressed', textures: { texture: 'securitycraft:block/keypad' } },
    'polished_blackstone_button_inventory': { parent: 'minecraft:block/button_inventory', textures: { texture: 'securitycraft:block/keypad' } },
    'heavy_weighted_pressure_plate_up': { parent: 'minecraft:block/pressure_plate_up', textures: { texture: 'securitycraft:block/landmine' } },
    'heavy_weighted_pressure_plate_down': { parent: 'minecraft:block/pressure_plate_down', textures: { texture: 'securitycraft:block/landmine' } },
    'light_weighted_pressure_plate_up': { parent: 'minecraft:block/pressure_plate_up', textures: { texture: 'securitycraft:block/bouncing_betty' } },
    'light_weighted_pressure_plate_down': { parent: 'minecraft:block/pressure_plate_down', textures: { texture: 'securitycraft:block/bouncing_betty' } },
    'dispenser': { parent: 'minecraft:block/orientable', textures: { top: 'securitycraft:block/steel_casing', front: 'minecraft:block/dispenser_front', side: 'securitycraft:block/steel_casing' } },
    'dispenser_vertical': { parent: 'minecraft:block/orientable_vertical', textures: { front: 'minecraft:block/dispenser_front_vertical', side: 'securitycraft:block/steel_casing' } },
    'dropper': { parent: 'minecraft:block/orientable', textures: { top: 'securitycraft:block/steel_casing', front: 'minecraft:block/dropper_front', side: 'securitycraft:block/steel_casing' } },
    'dropper_vertical': { parent: 'minecraft:block/orientable_vertical', textures: { front: 'minecraft:block/dropper_front_vertical', side: 'securitycraft:block/steel_casing' } }
  };
  for (const [modelName, jsonObj] of Object.entries(javaBlockModels)) {
    javaZip.file(`assets/minecraft/models/block/${modelName}.json`, JSON.stringify(jsonObj, null, 2));
  }

  // ---- BEDROCK PLACED-BLOCK TEXTURES ----
  const bedrockBlockOverrides = {
    'textures/blocks/chiseled_polished_blackstone': pngById.get('keycard_reader'),
    'textures/blocks/reinforced_deepslate_side': pngById.get('reinforced_deepslate'),
    'textures/blocks/reinforced_deepslate_top': pngById.get('reinforced_deepslate'),
    'textures/blocks/reinforced_deepslate_bottom': pngById.get('reinforced_deepslate'),
    'textures/blocks/tinted_glass': pngById.get('reinforced_glass'),
    'textures/blocks/crying_obsidian': pngById.get('reinforced_obsidian'),
    'textures/blocks/door_iron_upper': doorUpperPng,
    'textures/blocks/door_iron_lower': doorLowerPng,
    'textures/blocks/iron_trapdoor': pngById.get('reinforced_trapdoor'),
    'textures/blocks/iron_bars': pngById.get('reinforced_iron_bars'),
    'textures/blocks/observer_front': pngById.get('retinal_scanner'),
    'textures/blocks/observer_side': casingPng,
    'textures/blocks/observer_top': casingPng,
    'textures/blocks/observer_back': observerBackPng,
    'textures/blocks/observer_back_lit': observerBackOnPng,
    'textures/blocks/piston_top_normal': pngById.get('sentry'),
    'textures/blocks/piston_side': sentrySidePng,
    'textures/blocks/piston_bottom': casingPng,
    'textures/blocks/redstone_lamp_off': pngById.get('laser_block'),
    'textures/blocks/redstone_lamp_on': laserOnPng,
    'textures/blocks/dispenser_front_horizontal': pngById.get('security_camera'),
    'textures/blocks/dispenser_front_vertical': pngById.get('security_camera'),
    'textures/blocks/dropper_front_horizontal': pngById.get('inventory_scanner'),
    'textures/blocks/dropper_front_vertical': pngById.get('inventory_scanner'),
    'textures/blocks/blast_furnace_front_off': pngById.get('password_furnace'),
    'textures/blocks/blast_furnace_front_on': blastFurnaceOnPng,
    'textures/blocks/blast_furnace_side': casingPng,
    'textures/blocks/blast_furnace_top': casingPng,
    'textures/blocks/lodestone_side': pngById.get('trophy_system'),
    'textures/blocks/lodestone_top': pngById.get('trophy_system'),
    'textures/blocks/cartography_table_side1': pngById.get('cctv_monitor'),
    'textures/blocks/cartography_table_side2': casingPng,
    'textures/blocks/cartography_table_side3': casingPng,
    'textures/blocks/cartography_table_top': casingPng,
    'textures/blocks/rail_detector': pngById.get('track_mine'),
    'textures/blocks/rail_detector_powered': detectorRailOnPng,
    'textures/blocks/trip_wire_source': pngById.get('claymore'),
    'textures/blocks/hardened_clay_stained_light_blue': pngById.get('fake_water'),
    'textures/blocks/hardened_clay_stained_orange': pngById.get('fake_lava'),
    'textures/entity/chest/trapped': trappedChestEntityPng
  };
  for (const [texPath, pngBuf] of Object.entries(bedrockBlockOverrides)) {
    if (pngBuf) {
      bedrockZip.file(`${texPath}.png`, pngBuf);
      bedrockTextureList.push(texPath);
    }
  }

  // ---- JAVA 1.14-1.21.3 (models/item) + JAVA 1.21.4+/26.x (items) ----
  const CHEST_DISPLAY = {
    gui: { rotation: [30, 45, 0], translation: [0, 0, 0], scale: [0.625, 0.625, 0.625] },
    ground: { rotation: [0, 0, 0], translation: [0, 3, 0], scale: [0.25, 0.25, 0.25] },
    head: { rotation: [0, 180, 0], translation: [0, 0, 0], scale: [1, 1, 1] },
    fixed: { rotation: [0, 180, 0], translation: [0, 0, 0], scale: [0.5, 0.5, 0.5] },
    thirdperson_righthand: { rotation: [75, 315, 0], translation: [0, 2.5, 0], scale: [0.375, 0.375, 0.375] },
    firstperson_righthand: { rotation: [0, 315, 0], translation: [0, 0, 0], scale: [0.4, 0.4, 0.4] }
  };

  for (const [material, list] of byMaterial.entries()) {
    list.sort((a, b) => a.cmd - b.cmd);
    const first = list[0];

    // Legacy 1.14 - 1.21.3 & ViaVersion models/item/<mat>.json
    let legacyModel;
    if (first.isChest) {
      legacyModel = {
        parent: 'builtin/entity',
        textures: { particle: 'minecraft:block/oak_planks' },
        display: CHEST_DISPLAY,
        overrides: list.map(i => ({
          predicate: { custom_model_data: i.cmd },
          model: `securitycraft:item/${i.id}`
        }))
      };
    } else if (first.vanillaParent.startsWith('minecraft:block/')) {
      legacyModel = {
        parent: first.vanillaParent,
        overrides: list.map(i => ({
          predicate: { custom_model_data: i.cmd },
          model: `securitycraft:item/${i.id}`
        }))
      };
    } else {
      const vanillaItemParent = (material === 'iron_axe' || material === 'blaze_rod')
        ? 'minecraft:item/handheld'
        : 'minecraft:item/generated';
      legacyModel = {
        parent: vanillaItemParent,
        textures: { layer0: first.vanillaParent },
        overrides: list.map(i => ({
          predicate: { custom_model_data: i.cmd },
          model: `securitycraft:item/${i.id}`
        }))
      };
    }
    javaZip.file(`assets/minecraft/models/item/${material}.json`, JSON.stringify(legacyModel, null, 2));

    // Modern 1.21.4+ / 26.x items/<mat>.json
    let fallback;
    if (first.isChest) {
      fallback = {
        type: 'minecraft:special',
        base: `minecraft:item/${material}`,
        model: {
          type: 'minecraft:chest',
          texture: first.isChest === 'trapped' ? 'minecraft:trapped' : 'minecraft:normal'
        }
      };
    } else if (first.isClock) {
      fallback = {
        type: 'minecraft:range_dispatch',
        property: 'minecraft:time',
        source: 'daytime',
        scale: 64.0,
        entries: Array.from({ length: 64 }, (_, idx) => ({
          threshold: idx,
          model: { type: 'minecraft:model', model: `minecraft:item/clock_${String(idx).padStart(2, '0')}` }
        })),
        fallback: { type: 'minecraft:model', model: 'minecraft:item/clock_00' }
      };
    } else if (first.isCompass) {
      fallback = {
        type: 'minecraft:range_dispatch',
        property: 'minecraft:compass',
        target: 'recovery',
        scale: 32.0,
        entries: Array.from({ length: 32 }, (_, idx) => ({
          threshold: idx,
          model: { type: 'minecraft:model', model: `minecraft:item/recovery_compass_${String(idx).padStart(2, '0')}` }
        })),
        fallback: { type: 'minecraft:model', model: 'minecraft:item/recovery_compass_16' }
      };
    } else {
      fallback = {
        type: 'minecraft:model',
        model: `minecraft:item/${material}`
      };
    }

    const entries = [];
    for (const item of list) {
      entries.push({
        threshold: item.cmd,
        model: { type: 'minecraft:model', model: `securitycraft:item/${item.id}` }
      });
    }
    entries.push({
      threshold: list[list.length - 1].cmd + 1,
      model: fallback
    });

    javaZip.file(`assets/minecraft/items/${material}.json`, JSON.stringify({
      model: {
        type: 'minecraft:range_dispatch',
        property: 'minecraft:custom_model_data',
        index: 0,
        fallback,
        entries
      }
    }, null, 2));
  }

  // ---- FINALIZE BEDROCK & GEYSER MAPPINGS ----
  bedrockZip.file('textures/item_texture.json', JSON.stringify({
    resource_pack_name: 'SecurityCraft-Bedrock-Pack',
    texture_name: 'atlas.items',
    texture_data: bedrockTextureData
  }, null, 2));
  bedrockZip.file('textures/textures_list.json', JSON.stringify(bedrockTextureList, null, 2));

  const geyserJsonStr = JSON.stringify({
    format_version: '1',
    items: geyserMappingsItems
  }, null, 2);

  fs.writeFileSync(path.join(RES_DIR, 'geyser_securitycraft_items.json'), geyserJsonStr, 'utf-8');

  const javaPackBuf = await javaZip.generateAsync({ type: 'nodebuffer', compression: 'DEFLATE' });
  const bedrockPackBuf = await bedrockZip.generateAsync({ type: 'nodebuffer', compression: 'DEFLATE' });

  const javaOutPath = path.join(PUBLIC_DIR, 'SecurityCraft-Java-ViaVer-Pack.zip');
  const bedrockOutPath = path.join(PUBLIC_DIR, 'SecurityCraft-Bedrock-Pack.mcpack');
  fs.writeFileSync(javaOutPath, javaPackBuf);
  fs.writeFileSync(bedrockOutPath, bedrockPackBuf);
  fs.writeFileSync(path.join(RES_DIR, 'SecurityCraft-Bedrock-Pack.mcpack'), bedrockPackBuf);

  const readmeTxt = `======================================================================
  SECURITYCRAFT FORGE-STYLE CROSSPLAY RESOURCE PACKS (JAVA + BEDROCK)
======================================================================

1. JAVA EDITION & VIAVERSION (1.14 - 1.21.5+ / 26.x / Modded):
   - File: SecurityCraft-Java-ViaVer-Pack.zip
   - Single-Player / Client: Place into .minecraft/resourcepacks/ and enable!
   - Multiplayer Server: Host SecurityCraft-Java-ViaVer-Pack.zip over HTTPS and
     set resource-pack.enabled: true + resource-pack.url in config.yml
     (or server.properties) so Java & ViaVersion players get it automatically!
   - Placed Blocks: Directly replaces the Java block textures & targeted block
     models (Keypads, Sentries, Scanners, Keycard Readers, Reinforced Doors,
     Trapdoors, Mines, Lasers, Cameras) cleanly with zero floating 3D entities!

2. BEDROCK EDITION (GeyserMC / NetherNet):
   - Files: SecurityCraft-Bedrock-Pack.mcpack + geyser_custom_mappings/securitycraft_items.json
   - Automatic: SecurityCraftPaper automatically installs both into
     plugins/Geyser-Spigot/custom_mappings/ and plugins/Geyser-Spigot/packs/!
`;

  bundleZip.file('SecurityCraft-Java-ViaVer-Pack.zip', javaPackBuf);
  bundleZip.file('SecurityCraft-Bedrock-Pack.mcpack', bedrockPackBuf);
  bundleZip.file('geyser_custom_mappings/securitycraft_items.json', geyserJsonStr);
  bundleZip.file('README_RESOURCE_PACK.txt', readmeTxt);

  const bundleBuf = await bundleZip.generateAsync({ type: 'nodebuffer', compression: 'DEFLATE' });
  const bundleOutPath = path.join(PUBLIC_DIR, 'SecurityCraft-Crossplay-Packs.zip');
  fs.writeFileSync(bundleOutPath, bundleBuf);

  console.log('Generated Java+ViaVer Pack:', javaPackBuf.length, 'bytes ->', javaOutPath);
  console.log('Generated Bedrock .mcpack:', bedrockPackBuf.length, 'bytes ->', bedrockOutPath);
  console.log('Generated Crossplay Bundle:', bundleBuf.length, 'bytes ->', bundleOutPath);
}

main().catch(err => {
  console.error(err);
  process.exit(1);
});
