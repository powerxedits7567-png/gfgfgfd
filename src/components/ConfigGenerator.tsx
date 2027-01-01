import React, { useState } from 'react';
import { Sparkles, Copy, Check, Download, Sliders, RefreshCw, FileText } from 'lucide-react';
import { downloadBlob } from '../utils/zipExporter';

export const ConfigGenerator: React.FC = () => {
  const [enableGeyserForms, setEnableGeyserForms] = useState(true);
  const [enableViaBridge, setEnableViaBridge] = useState(true);
  const [enableModdedSupport, setEnableModdedSupport] = useState(true);
  const [geyserTransport, setGeyserTransport] = useState('nethernet');
  const [keypadPulseTicks, setKeypadPulseTicks] = useState(60);
  const [maxPasscodeAttempts, setMaxPasscodeAttempts] = useState(5);
  const [lockoutSeconds, setLockoutSeconds] = useState(30);

  const [laserMaxDistance, setLaserMaxDistance] = useState(25);
  const [damageIntruders, setDamageIntruders] = useState(true);
  const [damageAmount, setDamageAmount] = useState(4.0);
  const [laserParticle, setLaserParticle] = useState('REDSTONE');

  const [minePower, setMinePower] = useState(3.5);
  const [mineDamageTerrain, setMineDamageTerrain] = useState(false);
  const [allowWireCutter, setAllowWireCutter] = useState(true);

  const [enableAutoGeyserPack, setEnableAutoGeyserPack] = useState(true);
  const [enableJavaPackPush, setEnableJavaPackPush] = useState(false);
  const [javaPackUrl, setJavaPackUrl] = useState('');
  const [javaPackPrompt, setJavaPackPrompt] = useState('<aqua>SecurityCraft Forge-Style Textures (Java & ViaVersion)</aqua>');

  const [baseProtectionRadius, setBaseProtectionRadius] = useState(8);
  const [allowAuthorizedPlayers, setAllowAuthorizedPlayers] = useState(true);
  const [allowOpBypass, setAllowOpBypass] = useState(true);
  const [preventUnauthorizedPlacing, setPreventUnauthorizedPlacing] = useState(true);
  const [allowAvatarRoaming, setAllowAvatarRoaming] = useState(false);
  const [cctvRoamRadius, setCctvRoamRadius] = useState(0);
  const [loggerMaxActive, setLoggerMaxActive] = useState(54);
  const [loggerArchiveHours, setLoggerArchiveHours] = useState(24);

  const [copied, setCopied] = useState(false);

  const generatedYaml = `# ======================================================== #
#        SECURITYCRAFT FOR PAPERMC (BEDROCK & JAVA)        #
# ======================================================== #

settings:
  # Enable native Bedrock Custom Modal Forms via GeyserMC Cumulus API
  enable-geyser-forms: ${enableGeyserForms}
  unlock-recipes-on-join: true
  give-manual-on-join: true
  give-manual-in-creative: true
  
  # How long redstone signals stay on after valid PIN/Card (20 ticks = 1s)
  keypad-pulse-ticks: ${keypadPulseTicks}
  
  # Maximum failed attempts before keypad temporary lockout (0 to disable)
  max-passcode-attempts: ${maxPasscodeAttempts}
  lockout-seconds: ${lockoutSeconds}

laser-block:
  # Maximum distance in blocks laser beams can link
  max-distance: ${laserMaxDistance}
  # Deal shock damage to unauthorized intruders
  damage-intruders: ${damageIntruders}
  damage-amount: ${damageAmount.toFixed(1)}
  # Particle type used for laser beam (REDSTONE, CRIT, FLAME, SONIC_BOOM)
  particle-type: "${laserParticle}"
  play-alarm-sound: true

retinal-scanner:
  scan-distance: 4.0
  require-direct-look: true

landmines:
  # Explosion strength (TNT = 4.0)
  explosion-power: ${minePower.toFixed(1)}
  allow-wire-cutter-defuse: ${allowWireCutter}
  damage-terrain: ${mineDamageTerrain}

reinforced-blocks:
  indestructible-to-tnt: true
  indestructible-to-wither: true
  piston-push-immune: true

base-protection:
  # Radius in blocks around any Keypad, Keycard Reader, Retinal Scanner,
  # Reinforced Door/Trapdoor, or CCTV Desk where unauthorized players cannot
  # break, place, or blow up blocks to tunnel into a base (set to 0 to disable)
  radius: ${baseProtectionRadius}
  allow-authorized-players: ${allowAuthorizedPlayers}
  allow-op-bypass: ${allowOpBypass}
  prevent-unauthorized-placing: ${preventUnauthorizedPlacing}

cctv:
  # Keep false so players cannot fly/move their avatar through walls — only rotate the camera 360 degrees
  allow-avatar-roaming: ${allowAvatarRoaming}
  roam-radius: ${allowAvatarRoaming ? cctvRoamRadius : 0}

username-logger:
  # Maximum recent entries shown on Active Log pages before older logs move into Archive pages (27 per page)
  max-active-entries: ${loggerMaxActive}
  # Automatically move logs older than this many hours into Archive pages (never deleted; 0 to archive by count only)
  archive-after-hours: ${loggerArchiveHours}

compatibility:
  enable-viaversion-bridge: ${enableViaBridge}
  enable-modded-client-support: ${enableModdedSupport}
  auto-install-geyser-pack: ${enableAutoGeyserPack}
  geyser-transport: "${geyserTransport}"

resource-pack:
  # Set enabled: true and paste a direct HTTPS link to SecurityCraft-Java-ViaVer-Pack.zip
  # to automatically push Forge-style block & item textures to Java & ViaVersion players on join!
  enabled: ${enableJavaPackPush}
  url: "${javaPackUrl}"
  prompt: "${javaPackPrompt}"
`;

  const handleCopy = () => {
    navigator.clipboard.writeText(generatedYaml);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  const handleDownload = () => {
    const blob = new Blob([generatedYaml], { type: 'text/yaml;charset=utf-8' });
    downloadBlob(blob, 'config.yml');
  };

  const handleReset = () => {
    setEnableGeyserForms(true);
    setEnableViaBridge(true);
    setEnableModdedSupport(true);
    setGeyserTransport('nethernet');
    setKeypadPulseTicks(60);
    setMaxPasscodeAttempts(5);
    setLockoutSeconds(30);
    setLaserMaxDistance(25);
    setDamageIntruders(true);
    setDamageAmount(4.0);
    setLaserParticle('REDSTONE');
    setMinePower(3.5);
    setMineDamageTerrain(false);
    setAllowWireCutter(true);
    setEnableAutoGeyserPack(true);
    setEnableJavaPackPush(false);
    setJavaPackUrl('');
    setJavaPackPrompt('<aqua>SecurityCraft Forge-Style Textures (Java & ViaVersion)</aqua>');
    setBaseProtectionRadius(8);
    setAllowAuthorizedPlayers(true);
    setAllowOpBypass(true);
    setPreventUnauthorizedPlacing(true);
    setAllowAvatarRoaming(false);
    setCctvRoamRadius(0);
    setLoggerMaxActive(54);
    setLoggerArchiveHours(24);
  };

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 shadow-xl flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2">
            <Sliders className="w-5 h-5 text-pink-400" />
            <h2 className="text-lg font-bold text-slate-100">
              Interactive config.yml Generator
            </h2>
          </div>
          <p className="text-xs sm:text-sm text-slate-400 mt-1">
            Customize server parameters and export a ready-to-run configuration for your PaperMC server.
          </p>
        </div>

        <button
          onClick={handleReset}
          className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-300 text-xs font-semibold border border-slate-700 self-start sm:self-auto"
        >
          <RefreshCw className="w-3.5 h-3.5" />
          <span>Reset Defaults</span>
        </button>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left: Interactive Controls (6 cols) */}
        <div className="lg:col-span-6 space-y-4">
          {/* Keypad Settings */}
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-4 shadow-lg space-y-3">
            <h3 className="font-bold text-xs uppercase tracking-wider text-cyan-400 font-mono">
              Keypad & Access Control
            </h3>

            <div className="space-y-2 text-xs">
              <label className="flex items-center justify-between text-slate-300">
                <span>Enable Native Bedrock Forms (Geyser NetherNet):</span>
                <input
                  type="checkbox"
                  checked={enableGeyserForms}
                  onChange={e => setEnableGeyserForms(e.target.checked)}
                  className="rounded bg-slate-800 border-slate-700 text-cyan-500 focus:ring-0"
                />
              </label>

              <label className="flex items-center justify-between text-slate-300">
                <span>ViaVersion / ViaBackwards Bridge (1.8–26.x):</span>
                <input
                  type="checkbox"
                  checked={enableViaBridge}
                  onChange={e => setEnableViaBridge(e.target.checked)}
                  className="rounded bg-slate-800 border-slate-700 text-cyan-500 focus:ring-0"
                />
              </label>

              <label className="flex items-center justify-between text-slate-300">
                <span>Modded Clients (Forge/Fabric/NeoForge + JEI):</span>
                <input
                  type="checkbox"
                  checked={enableModdedSupport}
                  onChange={e => setEnableModdedSupport(e.target.checked)}
                  className="rounded bg-slate-800 border-slate-700 text-cyan-500 focus:ring-0"
                />
              </label>

              <div className="flex items-center justify-between text-slate-300">
                <span>Geyser Bedrock Transport:</span>
                <select
                  value={geyserTransport}
                  onChange={e => setGeyserTransport(e.target.value)}
                  className="bg-slate-950 border border-slate-700 rounded px-2 py-1 text-slate-200 font-mono text-xs"
                >
                  <option value="nethernet">nethernet (Modern Bedrock)</option>
                  <option value="both">both (Transition)</option>
                </select>
              </div>

              <div className="space-y-1">
                <div className="flex justify-between text-slate-300">
                  <span>Redstone Pulse Duration:</span>
                  <span className="font-mono text-cyan-400">{keypadPulseTicks} ticks ({(keypadPulseTicks / 20).toFixed(1)}s)</span>
                </div>
                <input
                  type="range"
                  min="10"
                  max="200"
                  step="10"
                  value={keypadPulseTicks}
                  onChange={e => setKeypadPulseTicks(Number(e.target.value))}
                  className="w-full accent-cyan-500"
                />
              </div>

              <div className="space-y-1">
                <div className="flex justify-between text-slate-300">
                  <span>Max Passcode Attempts Before Lockout:</span>
                  <span className="font-mono text-cyan-400">{maxPasscodeAttempts} attempts</span>
                </div>
                <input
                  type="range"
                  min="1"
                  max="10"
                  value={maxPasscodeAttempts}
                  onChange={e => setMaxPasscodeAttempts(Number(e.target.value))}
                  className="w-full accent-cyan-500"
                />
              </div>

              <div className="space-y-1">
                <div className="flex justify-between text-slate-300">
                  <span>Lockout Duration:</span>
                  <span className="font-mono text-cyan-400">{lockoutSeconds} seconds</span>
                </div>
                <input
                  type="range"
                  min="5"
                  max="120"
                  step="5"
                  value={lockoutSeconds}
                  onChange={e => setLockoutSeconds(Number(e.target.value))}
                  className="w-full accent-cyan-500"
                />
              </div>
            </div>
          </div>

          {/* Laser Tripwire Settings */}
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-4 shadow-lg space-y-3">
            <h3 className="font-bold text-xs uppercase tracking-wider text-red-400 font-mono">
              Laser Tripwire Parameters
            </h3>

            <div className="space-y-2 text-xs">
              <div className="space-y-1">
                <div className="flex justify-between text-slate-300">
                  <span>Maximum Beam Distance:</span>
                  <span className="font-mono text-red-400">{laserMaxDistance} blocks</span>
                </div>
                <input
                  type="range"
                  min="5"
                  max="50"
                  value={laserMaxDistance}
                  onChange={e => setLaserMaxDistance(Number(e.target.value))}
                  className="w-full accent-red-500"
                />
              </div>

              <label className="flex items-center justify-between text-slate-300">
                <span>Zap & Damage Unauthorized Intruders:</span>
                <input
                  type="checkbox"
                  checked={damageIntruders}
                  onChange={e => setDamageIntruders(e.target.checked)}
                  className="rounded bg-slate-800 border-slate-700 text-red-500 focus:ring-0"
                />
              </label>

              {damageIntruders && (
                <div className="space-y-1">
                  <div className="flex justify-between text-slate-300">
                    <span>Intruder Shock Damage:</span>
                    <span className="font-mono text-red-400">{damageAmount} ({damageAmount / 2} Hearts)</span>
                  </div>
                  <input
                    type="range"
                    min="1"
                    max="10"
                    step="0.5"
                    value={damageAmount}
                    onChange={e => setDamageAmount(Number(e.target.value))}
                    className="w-full accent-red-500"
                  />
                </div>
              )}

              <div className="flex items-center justify-between text-slate-300">
                <span>Laser Particle Type:</span>
                <select
                  value={laserParticle}
                  onChange={e => setLaserParticle(e.target.value)}
                  className="bg-slate-950 border border-slate-700 rounded px-2 py-1 text-slate-200 font-mono text-xs"
                >
                  <option value="REDSTONE">REDSTONE (Crimson Dust)</option>
                  <option value="CRIT">CRIT (Copper Spark)</option>
                  <option value="FLAME">FLAME (Fire Beam)</option>
                  <option value="SONIC_BOOM">SONIC_BOOM (Warden Ring)</option>
                </select>
              </div>
            </div>
          </div>

          {/* Explosives & Mines */}
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-4 shadow-lg space-y-3">
            <h3 className="font-bold text-xs uppercase tracking-wider text-amber-400 font-mono">
              Landmines & Blast Protection
            </h3>

            <div className="space-y-2 text-xs">
              <div className="space-y-1">
                <div className="flex justify-between text-slate-300">
                  <span>Landmine Explosion Power:</span>
                  <span className="font-mono text-amber-400">{minePower} (TNT is 4.0)</span>
                </div>
                <input
                  type="range"
                  min="1"
                  max="8"
                  step="0.5"
                  value={minePower}
                  onChange={e => setMinePower(Number(e.target.value))}
                  className="w-full accent-amber-500"
                />
              </div>

              <label className="flex items-center justify-between text-slate-300">
                <span>Damage Surrounding Terrain Blocks:</span>
                <input
                  type="checkbox"
                  checked={mineDamageTerrain}
                  onChange={e => setMineDamageTerrain(e.target.checked)}
                  className="rounded bg-slate-800 border-slate-700 text-amber-500 focus:ring-0"
                />
              </label>

              <label className="flex items-center justify-between text-slate-300">
                <span>Allow Shears / Wire Cutters to Defuse:</span>
                <input
                  type="checkbox"
                  checked={allowWireCutter}
                  onChange={e => setAllowWireCutter(e.target.checked)}
                  className="rounded bg-slate-800 border-slate-700 text-amber-500 focus:ring-0"
                />
              </label>
            </div>
          </div>

          {/* Base Perimeter Break Protection */}
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-4 shadow-lg space-y-3">
            <h3 className="font-bold text-xs uppercase tracking-wider text-sky-400 font-mono">
              Base Perimeter Anti-Break Shield
            </h3>

            <div className="space-y-2 text-xs">
              <div className="space-y-1">
                <div className="flex justify-between text-slate-300">
                  <span>Base Protection Radius (around Doors/Keypads):</span>
                  <span className="font-mono text-sky-400">
                    {baseProtectionRadius === 0 ? 'Disabled (0)' : `${baseProtectionRadius} blocks`}
                  </span>
                </div>
                <input
                  type="range"
                  min="0"
                  max="32"
                  step="1"
                  value={baseProtectionRadius}
                  onChange={e => setBaseProtectionRadius(Number(e.target.value))}
                  className="w-full accent-sky-500"
                />
              </div>

              <label className="flex items-center justify-between text-slate-300">
                <span>Allow Owner &amp; Whitelisted Players to Edit Base:</span>
                <input
                  type="checkbox"
                  checked={allowAuthorizedPlayers}
                  onChange={e => setAllowAuthorizedPlayers(e.target.checked)}
                  className="rounded bg-slate-800 border-slate-700 text-sky-500 focus:ring-0"
                />
              </label>

              <label className="flex items-center justify-between text-slate-300">
                <span>Block Unauthorized Block Placing Inside Base:</span>
                <input
                  type="checkbox"
                  checked={preventUnauthorizedPlacing}
                  onChange={e => setPreventUnauthorizedPlacing(e.target.checked)}
                  className="rounded bg-slate-800 border-slate-700 text-sky-500 focus:ring-0"
                />
              </label>

              <label className="flex items-center justify-between text-slate-300">
                <span>Allow Server OPs to Bypass Base Radius:</span>
                <input
                  type="checkbox"
                  checked={allowOpBypass}
                  onChange={e => setAllowOpBypass(e.target.checked)}
                  className="rounded bg-slate-800 border-slate-700 text-sky-500 focus:ring-0"
                />
              </label>

              <div className="space-y-2 pt-2 border-t border-slate-800">
                <label className="flex items-center justify-between text-slate-300">
                  <span>Allow Avatar Roaming in CCTV (False = Rotate Cam Only):</span>
                  <input
                    type="checkbox"
                    checked={allowAvatarRoaming}
                    onChange={e => setAllowAvatarRoaming(e.target.checked)}
                    className="rounded bg-slate-800 border-slate-700 text-sky-500 focus:ring-0"
                  />
                </label>

                {allowAvatarRoaming && (
                  <div className="space-y-1">
                    <div className="flex justify-between text-slate-300">
                      <span>CCTV Roam Radius:</span>
                      <span className="font-mono text-sky-400">{cctvRoamRadius} blocks</span>
                    </div>
                    <input
                      type="range"
                      min="0"
                      max="48"
                      step="1"
                      value={cctvRoamRadius}
                      onChange={e => setCctvRoamRadius(Number(e.target.value))}
                      className="w-full accent-sky-500"
                    />
                  </div>
                )}

                <div className="space-y-1 pt-2 border-t border-slate-800">
                  <div className="flex justify-between text-slate-300">
                    <span>Username Logger Active Cap (Before Archive):</span>
                    <span className="font-mono text-sky-400">{loggerMaxActive} entries</span>
                  </div>
                  <input
                    type="range"
                    min="27"
                    max="270"
                    step="27"
                    value={loggerMaxActive}
                    onChange={e => setLoggerMaxActive(Number(e.target.value))}
                    className="w-full accent-sky-500"
                  />
                </div>

                <div className="space-y-1">
                  <div className="flex justify-between text-slate-300">
                    <span>Auto-Archive Logs After:</span>
                    <span className="font-mono text-sky-400">
                      {loggerArchiveHours === 0 ? 'Count Only' : `${loggerArchiveHours} hours`}
                    </span>
                  </div>
                  <input
                    type="range"
                    min="0"
                    max="168"
                    step="6"
                    value={loggerArchiveHours}
                    onChange={e => setLoggerArchiveHours(Number(e.target.value))}
                    className="w-full accent-sky-500"
                  />
                </div>
              </div>
            </div>
          </div>

          {/* Resource Packs & 3D Block Textures */}
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-4 shadow-lg space-y-3">
            <h3 className="font-bold text-xs uppercase tracking-wider text-emerald-400 font-mono">
              Forge-Style Resource Packs &amp; 3D Block Overlays
            </h3>

            <div className="space-y-2.5 text-xs">
              <label className="flex items-center justify-between text-slate-300">
                <span>Auto-Install Bedrock .mcpack into Geyser-Spigot:</span>
                <input
                  type="checkbox"
                  checked={enableAutoGeyserPack}
                  onChange={e => setEnableAutoGeyserPack(e.target.checked)}
                  className="rounded bg-slate-800 border-slate-700 text-emerald-500 focus:ring-0"
                />
              </label>

              <label className="flex items-center justify-between text-slate-300">
                <span>Auto-Push Java &amp; ViaVersion Pack on Join:</span>
                <input
                  type="checkbox"
                  checked={enableJavaPackPush}
                  onChange={e => setEnableJavaPackPush(e.target.checked)}
                  className="rounded bg-slate-800 border-slate-700 text-emerald-500 focus:ring-0"
                />
              </label>

              <div className="space-y-1">
                <label className="block text-slate-300">
                  Direct HTTPS URL to SecurityCraft-Java-ViaVer-Pack.zip:
                </label>
                <input
                  type="text"
                  placeholder="https://example.com/SecurityCraft-Java-ViaVer-Pack.zip"
                  value={javaPackUrl}
                  onChange={e => setJavaPackUrl(e.target.value)}
                  className="w-full bg-slate-950 border border-slate-700 rounded px-2.5 py-1.5 text-slate-200 font-mono text-xs focus:border-emerald-500 focus:outline-none"
                />
              </div>
            </div>
          </div>
        </div>

        {/* Right: Live YAML Output (6 cols) */}
        <div className="lg:col-span-6 bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-xl flex flex-col">
          <div className="p-3.5 bg-slate-950 border-b border-slate-800 flex items-center justify-between">
            <span className="text-xs font-mono font-bold text-slate-300 flex items-center gap-2">
              <FileText className="w-4 h-4 text-cyan-400" />
              Generated config.yml
            </span>

            <div className="flex items-center gap-2">
              <button
                onClick={handleCopy}
                className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-200 text-xs font-semibold border border-slate-700 transition"
              >
                {copied ? <Check className="w-3.5 h-3.5 text-emerald-400" /> : <Copy className="w-3.5 h-3.5" />}
                <span>{copied ? 'Copied' : 'Copy'}</span>
              </button>
              <button
                onClick={handleDownload}
                className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-cyan-600 hover:bg-cyan-500 text-white text-xs font-semibold transition shadow"
              >
                <Download className="w-3.5 h-3.5" />
                <span>Save config.yml</span>
              </button>
            </div>
          </div>

          <div className="p-4 bg-[#0f172a] font-mono text-xs text-pink-300 overflow-x-auto flex-1 leading-relaxed whitespace-pre scrollbar-thin">
            {generatedYaml}
          </div>
        </div>
      </div>
    </div>
  );
};
