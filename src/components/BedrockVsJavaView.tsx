import React, { useState } from 'react';
import { 
  Smartphone, Monitor, ArrowLeftRight, CheckCircle2, XCircle, 
  Layers, ShieldAlert, Cpu, Network, Radio, KeyRound 
} from 'lucide-react';
import { sounds } from '../utils/soundEffects';

export const BedrockVsJavaView: React.FC = () => {
  const [activeInteractiveSide, setActiveInteractiveSide] = useState<'both' | 'bedrock' | 'java'>('both');
  const [bedrockPin, setBedrockPin] = useState('1337');
  const [javaPin, setJavaPin] = useState('');
  const [lastActionStatus, setLastActionStatus] = useState<string | null>(null);

  const handleBedrockSubmit = () => {
    sounds.playGranted();
    setLastActionStatus('Bedrock Cumulus Form: Dispatched ModalFormResponsePacket -> Paper handled verification -> Pulsed redstone!');
    setTimeout(() => setLastActionStatus(null), 4000);
  };

  const handleJavaSlotClick = (digit: string) => {
    sounds.playClick();
    if (javaPin.length < 4) {
      const next = javaPin + digit;
      setJavaPin(next);
      if (next.length === 4) {
        if (next === '1337') {
          sounds.playGranted();
          setLastActionStatus('Java InventoryClickEvent: Slotted valid PIN [1337] -> Paper triggered redstone pulse!');
        } else {
          sounds.playDenied();
          setLastActionStatus('Java InventoryClickEvent: Invalid PIN -> Resetting slot buffer.');
          setTimeout(() => setJavaPin(''), 1000);
        }
      }
    }
  };

  return (
    <div className="space-y-6">
      {/* Overview Banner */}
      <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 shadow-xl">
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
          <div>
            <div className="flex items-center gap-2">
              <ArrowLeftRight className="w-5 h-5 text-cyan-400" />
              <h2 className="text-lg font-bold text-slate-100">
                Bedrock vs Java Architecture Comparison
              </h2>
            </div>
            <p className="text-xs sm:text-sm text-slate-400 mt-1">
              Why Forge fails on Bedrock, and how our PaperMC plugin provides native SecurityCraft functionality to both clients.
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2 text-xs font-mono">
            <span className="px-2.5 py-1 rounded bg-emerald-500/10 text-emerald-400 border border-emerald-500/30">
              Bedrock NetherNet (19132 TCP+UDP)
            </span>
            <span className="text-slate-600">⇄</span>
            <span className="px-2.5 py-1 rounded bg-blue-500/10 text-blue-400 border border-blue-500/30">
              Java / Modded / ViaVersion (25565)
            </span>
          </div>
        </div>
      </div>

      {/* Side by Side Dual Viewport */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
        {/* Bedrock Mobile / Console View */}
        <div className="bg-slate-900 border-2 border-emerald-500/40 rounded-xl overflow-hidden shadow-2xl flex flex-col">
          <div className="p-3.5 bg-gradient-to-r from-emerald-950/60 to-slate-950 border-b border-emerald-900/40 flex items-center justify-between">
            <div className="flex items-center gap-2">
              <Smartphone className="w-4 h-4 text-emerald-400" />
              <span className="font-bold text-xs sm:text-sm text-emerald-300">
                Minecraft Bedrock Edition (Geyser Crossplay)
              </span>
            </div>
            <span className="text-[10px] font-mono bg-emerald-500/20 text-emerald-400 px-2 py-0.5 rounded border border-emerald-500/30">
              iOS / Android / Xbox / Switch
            </span>
          </div>

          <div className="p-5 flex-1 flex flex-col items-center justify-center bg-slate-950 relative">
            <div className="w-full max-w-xs bg-slate-800/90 border border-slate-600 rounded-xl p-4 shadow-2xl space-y-3">
              <div className="flex items-center justify-between border-b border-slate-700 pb-2">
                <span className="text-xs font-bold text-slate-200">
                  SecurityCraft Keypad Form
                </span>
                <span className="text-[10px] font-mono text-emerald-400">
                  Native Modal
                </span>
              </div>

              <div className="space-y-1">
                <label className="text-[11px] text-slate-400">Enter Security Passcode:</label>
                <input
                  type="text"
                  value={bedrockPin}
                  onChange={e => setBedrockPin(e.target.value)}
                  className="w-full bg-slate-900 border border-slate-700 rounded p-2 text-xs font-mono text-cyan-300 focus:outline-none focus:border-emerald-500"
                />
              </div>

              <div className="flex items-center justify-between text-xs pt-1">
                <span className="text-slate-400">Pulse Mode:</span>
                <span className="text-emerald-400 font-mono font-bold">60 Ticks (3s)</span>
              </div>

              <button
                onClick={handleBedrockSubmit}
                className="w-full py-2 bg-emerald-600 hover:bg-emerald-500 text-white rounded font-bold text-xs shadow transition active:scale-95"
              >
                Submit Form
              </button>
            </div>

            <div className="mt-4 text-[11px] text-slate-400 text-center max-w-xs">
              <span className="text-emerald-400 font-semibold">Native Experience:</span> Opens Bedrock's built-in touchscreen keyboard on mobile and controller navigation on Xbox/PlayStation.
            </div>
          </div>

          <div className="p-3 bg-slate-950 border-t border-slate-800 text-xs font-mono text-slate-400 space-y-1">
            <div className="text-emerald-400 font-bold">How it works on Paper:</div>
            <div>1. Player taps Keypad block</div>
            <div>2. Geyser intercepts NetherNet WebRTC packet</div>
            <div>3. Plugin sends <code className="text-slate-300">CustomForm</code> via Cumulus API</div>
            <div>4. Form response verifies PIN and pulses redstone</div>
          </div>
        </div>

        {/* Java Desktop View */}
        <div className="bg-slate-900 border-2 border-blue-500/40 rounded-xl overflow-hidden shadow-2xl flex flex-col">
          <div className="p-3.5 bg-gradient-to-r from-blue-950/60 to-slate-950 border-b border-blue-900/40 flex items-center justify-between">
            <div className="flex items-center gap-2">
              <Monitor className="w-4 h-4 text-blue-400" />
              <span className="font-bold text-xs sm:text-sm text-blue-300">
                Minecraft Java Edition (Standard Client)
              </span>
            </div>
            <span className="text-[10px] font-mono bg-blue-500/20 text-blue-400 px-2 py-0.5 rounded border border-blue-500/30">
              PC / Mac / Linux
            </span>
          </div>

          <div className="p-5 flex-1 flex flex-col items-center justify-center bg-slate-950 relative">
            <div className="w-full max-w-xs bg-[#c6c6c6] border-4 border-[#373737] rounded p-3 text-slate-900 shadow-2xl space-y-2">
              <div className="flex items-center justify-between font-mono font-bold text-xs border-b-2 border-[#8b8b8b] pb-1">
                <span>SecurityCraft Keypad</span>
                <span className="text-[10px] text-slate-600">Slots 1-9</span>
              </div>

              <div className="bg-slate-900 text-amber-400 font-mono font-bold p-2 text-center rounded border border-[#373737] text-xs tracking-widest">
                {javaPin ? javaPin.replace(/./g, '• ') : 'ENTER 4-DIGIT PIN'}
              </div>

              <div className="grid grid-cols-3 gap-1 pt-1">
                {['1', '2', '3', '4', '5', '6', '7', '8', '9'].map(num => (
                  <button
                    key={num}
                    onClick={() => handleJavaSlotClick(num)}
                    className="py-1.5 bg-[#dcdcdc] hover:bg-white border-2 border-b-slate-600 border-r-slate-600 border-t-white border-l-white font-mono font-bold text-xs"
                  >
                    {num}
                  </button>
                ))}
              </div>

              <div className="flex justify-between pt-1">
                <button
                  onClick={() => setJavaPin('')}
                  className="px-2 py-1 bg-red-200 hover:bg-red-300 border border-slate-600 text-[10px] font-mono font-bold"
                >
                  Clear
                </button>
                <span className="text-[10px] font-mono text-slate-600">Target: 1337</span>
              </div>
            </div>

            <div className="mt-4 text-[11px] text-slate-400 text-center max-w-xs">
              <span className="text-blue-400 font-semibold">Standard Chest Inventory:</span> Java players use standard inventory mouse clicking with custom item slot lore and titles.
            </div>
          </div>

          <div className="p-3 bg-slate-950 border-t border-slate-800 text-xs font-mono text-slate-400 space-y-1">
            <div className="text-blue-400 font-bold">How it works on Paper:</div>
            <div>1. Player right-clicks Keypad button</div>
            <div>2. Server creates 27-slot Bukkit Inventory</div>
            <div>3. Intercepts <code className="text-slate-300">InventoryClickEvent</code></div>
            <div>4. Cancels slot dragging and checks submitted PIN</div>
          </div>
        </div>
      </div>

      {lastActionStatus && (
        <div className="p-3 rounded-lg bg-emerald-500/20 border border-emerald-500 text-emerald-300 text-xs font-mono text-center animate-pulse">
          {lastActionStatus}
        </div>
      )}

      {/* Deep Dive Matrix: Forge vs Paper Crossplay */}
      <div className="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-xl">
        <div className="p-4 bg-slate-950 border-b border-slate-800 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <ShieldAlert className="w-4 h-4 text-cyan-400" />
            <h3 className="font-bold text-sm text-slate-200">
              Detailed Technical Matrix: Forge Mod vs PaperMC Crossplay Plugin
            </h3>
          </div>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-950 text-slate-400 border-b border-slate-800 font-mono">
              <tr>
                <th className="p-3">Feature</th>
                <th className="p-3 text-red-400">Forge SecurityCraft (Geforce132)</th>
                <th className="p-3 text-emerald-400">PaperMC Crossplay Port (Our Solution)</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800 text-slate-300">
              <tr className="hover:bg-slate-850">
                <td className="p-3 font-semibold text-slate-100">Bedrock Edition Support</td>
                <td className="p-3 text-red-400 flex items-center gap-1.5">
                  <XCircle className="w-4 h-4 shrink-0" />
                  <span>Impossible (Forge bytecode cannot execute on Bedrock)</span>
                </td>
                <td className="p-3 text-emerald-400">
                  <div className="flex items-center gap-1.5">
                    <CheckCircle2 className="w-4 h-4 shrink-0" />
                    <span>100% Native Crossplay via GeyserMC + Floodgate</span>
                  </div>
                </td>
              </tr>
              <tr className="hover:bg-slate-850">
                <td className="p-3 font-semibold text-slate-100">Client Installation</td>
                <td className="p-3 text-slate-400">
                  Every player MUST install Forge/NeoForge client + SecurityCraft.jar
                </td>
                <td className="p-3 text-emerald-400 font-semibold">
                  Works on Vanilla, Modded (Fabric/Forge/NeoForge + JEI/REI), &amp; ViaVersion (1.8–26.x)!
                </td>
              </tr>
              <tr className="hover:bg-slate-850">
                <td className="p-3 font-semibold text-slate-100">Keypad & Password GUI</td>
                <td className="p-3 text-slate-400">
                  Custom OpenGL / Screen class rendered client-side
                </td>
                <td className="p-3 text-slate-300">
                  Bedrock uses native <span className="text-emerald-400 font-semibold">Cumulus Modal Forms</span>; Java uses Chest UI
                </td>
              </tr>
              <tr className="hover:bg-slate-850">
                <td className="p-3 font-semibold text-slate-100">Laser Tripwires</td>
                <td className="p-3 text-slate-400">
                  Client-side custom renderer (TileEntityRenderer)
                </td>
                <td className="p-3 text-slate-300">
                  Server-side Paper scheduler spawning redstone dust particles translated to Bedrock
                </td>
              </tr>
              <tr className="hover:bg-slate-850">
                <td className="p-3 font-semibold text-slate-100">Reinforced Blocks Protection</td>
                <td className="p-3 text-slate-400">
                  Custom Block blockstate with high blast resistance
                </td>
                <td className="p-3 text-slate-300">
                  Server cancels <code className="text-slate-400">BlockBreakEvent</code> and <code className="text-slate-400">EntityExplodeEvent</code>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
};
