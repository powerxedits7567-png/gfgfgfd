import React, { useState } from 'react';
import { 
  Server, Smartphone, Download, Terminal, Shield, Check, 
  Copy, ExternalLink, HelpCircle, AlertCircle, ChevronDown, ChevronUp 
} from 'lucide-react';

export const BedrockCrossplayGuide: React.FC = () => {
  const [copiedCmd, setCopiedCmd] = useState<string | null>(null);
  const [openFaq, setOpenFaq] = useState<number | null>(0);

  const copyToClipboard = (text: string, id: string) => {
    navigator.clipboard.writeText(text);
    setCopiedCmd(id);
    setTimeout(() => setCopiedCmd(null), 2000);
  };

  const steps = [
    {
      num: '1',
      title: 'Install PaperMC Server (1.20 or 1.21+)',
      desc: 'PaperMC provides the high-performance Bukkit/Spigot server foundation with modern scheduler APIs and event cancellation hooks.',
      code: `# Download latest PaperMC jar (Java 21 required)
curl -o paper.jar https://api.papermc.io/v2/projects/paper/versions/1.20.6/builds/148/downloads/paper-1.20.6-148.jar
java -Xms4G -Xmx4G -jar paper.jar --nogui`,
      codeId: 'step1'
    },
    {
      num: '2',
      title: 'Install GeyserMC (NetherNet), Floodgate & ViaVersion',
      desc: 'Geyser translates Bedrock NetherNet WebRTC + HTTP/TCP signaling to PaperMC. ViaVersion & ViaBackwards let Java 1.8–26.x and modded Fabric/Forge/NeoForge clients join seamlessly.',
      code: `# Place Geyser-Spigot, Floodgate, and optional ViaVersion inside plugins/
cd plugins
curl -Lo Geyser-Spigot.jar https://download.geysermc.org/v2/projects/geyser/versions/latest/builds/latest/downloads/spigot
curl -Lo floodgate-spigot.jar https://download.geysermc.org/v2/projects/floodgate/versions/latest/builds/latest/downloads/spigot
# Optional cross-version & modded support:
curl -Lo ViaVersion.jar https://hangar.papermc.io/api/v1/projects/ViaVersion/versions/latest/PAPER/download`,
      codeId: 'step2'
    },
    {
      num: '3',
      title: 'Install SecurityCraft-Paper Crossplay Plugin',
      desc: 'Drop the compiled SecurityCraft-Paper JAR into plugins/. Works natively for Vanilla, Modded (JEI/REI/EMI recipe sync), ViaVersion, and Bedrock NetherNet.',
      code: `# Drop the compiled SecurityCraft-Paper plugin into plugins/
cp SecurityCraft-Paper-2.0.0-CROSSPLAY.jar plugins/
# Reload via PlugMan or restart Paper server, then test with /sc status`,
      codeId: 'step3'
    },
    {
      num: '4',
      title: 'Configure GeyserMC NetherNet (Replaces RakNet) & Ports',
      desc: 'Modern Bedrock uses NetherNet (WebRTC UDP + HTTP/TCP signaling) instead of RakNet. Open BOTH TCP & UDP on 19132 for builtin signaling, or use signaling.mode: nxs.',
      code: `# plugins/Geyser-Spigot/config.yml (NetherNet):
bedrock:
  address: 0.0.0.0
  port: 19132
  transport: nethernet   # nethernet (modern Bedrock), or both
signaling:
  mode: builtin          # builtin (open TCP+UDP 19132) or nxs

# Firewall / Docker / Router ports:
# Port 25565 (TCP)       -> Java / Modded / ViaVersion clients
# Port 19132 (TCP + UDP) -> Bedrock NetherNet signaling + WebRTC
# NAT / VPS Flag: -DgeyserAdvertiseAddresses=YOUR_PUBLIC_IP:19132`,
      codeId: 'step4'
    }
  ];

  const faqs = [
    {
      q: 'Why can’t I just run the original Forge SecurityCraft mod on Bedrock?',
      a: 'Forge is built exclusively for Minecraft Java Edition. Its mods run compiled Java bytecode (.jar) on both the server and the client machine. Bedrock Edition (written in C++ for Android, iOS, Xbox, PlayStation, and Switch) cannot execute Java bytecode or Forge mod loaders. The ONLY way Bedrock players can join a server with SecurityCraft features is if the security logic is executed entirely on a Paper server with GeyserMC translating the visuals and menus.'
    },
    {
      q: 'Do Bedrock players have to install any resource pack or addon?',
      a: 'No! The plugin is designed to work completely vanilla out-of-the-box. It uses vanilla buttons for keypads, custom named player heads for scanners, redstone dust particles for laser tripwires, and pressure plates for landmines. Bedrock players can join with vanilla Minecraft and enjoy full keypad forms and laser security without downloading anything.'
    },
    {
      q: 'Can I add custom 3D models for the Keypad, Lasers, and Scanners?',
      a: 'Yes! If you want custom block models, the plugin supports CustomModelData. You can use ItemsAdder, Oraxen, or Geyser’s custom block mapping feature to push custom block textures to both Java and Bedrock.'
    },
    {
      q: 'How does the Keypad work for mobile touchscreens?',
      a: 'When a Bedrock player taps a Keypad block, our GeyserFormHook detects that they are a Bedrock player via GeyserApi and immediately pops up a native Bedrock Custom Modal Form on their screen with an onscreen numeric PIN pad. On Java, it opens a Chest Inventory GUI.'
    }
  ];

  return (
    <div className="space-y-6">
      {/* Header */}
      <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 shadow-xl flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2">
            <Server className="w-5 h-5 text-purple-400" />
            <h2 className="text-lg font-bold text-slate-100">
              PaperMC + GeyserMC Setup & Installation Guide
            </h2>
          </div>
          <p className="text-xs sm:text-sm text-slate-400 mt-1">
            Complete walkthrough to set up cross-platform SecurityCraft for your Minecraft server.
          </p>
        </div>
        <div className="flex items-center gap-2 text-xs">
          <span className="px-2.5 py-1 rounded bg-purple-500/10 text-purple-300 border border-purple-500/30 font-mono">
            Paper 1.20+ / 1.21+
          </span>
        </div>
      </div>

      {/* Step by Step Setup List */}
      <div className="space-y-4">
        {steps.map(step => (
          <div key={step.num} className="bg-slate-900 border border-slate-800 rounded-xl p-5 shadow-lg space-y-3">
            <div className="flex items-start justify-between gap-3">
              <div className="flex items-center gap-3">
                <span className="w-8 h-8 rounded-lg bg-gradient-to-br from-cyan-500 to-purple-600 text-white font-bold flex items-center justify-center text-sm shadow">
                  {step.num}
                </span>
                <div>
                  <h3 className="font-bold text-sm text-slate-200">{step.title}</h3>
                  <p className="text-xs text-slate-400 mt-0.5">{step.desc}</p>
                </div>
              </div>

              <button
                onClick={() => copyToClipboard(step.code, step.codeId)}
                className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-300 text-xs font-semibold border border-slate-700 transition shrink-0"
              >
                {copiedCmd === step.codeId ? (
                  <>
                    <Check className="w-3.5 h-3.5 text-emerald-400" />
                    <span>Copied!</span>
                  </>
                ) : (
                  <>
                    <Copy className="w-3.5 h-3.5" />
                    <span>Copy Commands</span>
                  </>
                )}
              </button>
            </div>

            {/* Code Box */}
            <div className="bg-slate-950 p-3.5 rounded-lg border border-slate-800 font-mono text-xs text-cyan-300 overflow-x-auto leading-relaxed">
              <pre>{step.code}</pre>
            </div>
          </div>
        ))}
      </div>

      {/* Admin Commands Reference */}
      <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 shadow-xl space-y-4">
        <div className="flex items-center gap-2">
          <Terminal className="w-5 h-5 text-cyan-400" />
          <h3 className="font-bold text-sm text-slate-200">
            In-Game Server Commands & Permissions
          </h3>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-3 text-xs">
          <div className="p-3 bg-slate-950 rounded-lg border border-emerald-500/40 space-y-1">
            <div className="font-mono text-emerald-400 font-bold">/sc (or /sc menu)</div>
            <p className="text-slate-300">Opens the interactive SecurityCraft Catalog GUI (Java Chest Menu or Bedrock Native Form) containing all 45 blocks, traps, reinforced blocks, and tools.</p>
            <span className="text-[10px] text-slate-500 font-mono">Permission: securitycraft.use</span>
          </div>

          <div className="p-3 bg-slate-950 rounded-lg border border-slate-800 space-y-1">
            <div className="font-mono text-cyan-400 font-bold">/sc give &lt;item|all&gt; [amount]</div>
            <p className="text-slate-400">Gives any SecurityCraft block or tool with full Tab-Completion (use <code>all</code> to grab the whole kit).</p>
            <span className="text-[10px] text-slate-500 font-mono">Permission: securitycraft.admin.give</span>
          </div>

          <div className="p-3 bg-slate-950 rounded-lg border border-slate-800 space-y-1">
            <div className="font-mono text-cyan-400 font-bold">/sc book &amp; /sc whitelist &lt;add|remove&gt; &lt;player&gt;</div>
            <p className="text-slate-400">Gives the SecurityCraft Manual or trusts friends on the security block you are looking at.</p>
            <span className="text-[10px] text-slate-500 font-mono">Permission: securitycraft.use</span>
          </div>

          <div className="p-3 bg-slate-950 rounded-lg border border-slate-800 space-y-1">
            <div className="font-mono text-cyan-400 font-bold">/givekeycard &lt;player&gt; &lt;1-5&gt;</div>
            <p className="text-slate-400">Issues a security clearance keycard with level 1 through 5 metadata tags.</p>
            <span className="text-[10px] text-slate-500 font-mono">Permission: securitycraft.admin.give</span>
          </div>

          <div className="p-3 bg-slate-950 rounded-lg border border-slate-800 space-y-1">
            <div className="font-mono text-cyan-400 font-bold">/sc recipe &lt;item&gt; &amp; /sc kit</div>
            <p className="text-slate-400">Opens the interactive 3x3 crafting table viewer (works on ViaVersion 1.8–26.x &amp; modded clients) or gives the 9-item starter kit.</p>
            <span className="text-[10px] text-slate-500 font-mono">Permission: securitycraft.use</span>
          </div>

          <div className="p-3 bg-slate-950 rounded-lg border border-slate-800 space-y-1">
            <div className="font-mono text-cyan-400 font-bold">/sc cctv &amp; /sc camname &lt;label&gt;</div>
            <p className="text-slate-400">Opens the persistent CCTV Control Room GUI, names a looked-at camera, or toggles Night Vision with <code>/sc camnv</code>.</p>
            <span className="text-[10px] text-slate-500 font-mono">Permission: securitycraft.use</span>
          </div>

          <div className="p-3 bg-slate-950 rounded-lg border border-slate-800 space-y-1">
            <div className="font-mono text-cyan-400 font-bold">/sc status &amp; /sc reload</div>
            <p className="text-slate-400">Inspects ViaVersion, Modded Forge/Fabric, and Bedrock NetherNet status, or PlugMan-safe reloads config &amp; recipes.</p>
            <span className="text-[10px] text-slate-500 font-mono">Permission: securitycraft.use / admin.reload</span>
          </div>
        </div>
      </div>

      {/* FAQ Section */}
      <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 shadow-xl space-y-3">
        <div className="flex items-center gap-2">
          <HelpCircle className="w-5 h-5 text-amber-400" />
          <h3 className="font-bold text-sm text-slate-200">
            Frequently Asked Questions (Crossplay FAQ)
          </h3>
        </div>

        <div className="space-y-2">
          {faqs.map((faq, index) => {
            const isOpen = openFaq === index;
            return (
              <div key={index} className="border border-slate-800 rounded-lg overflow-hidden bg-slate-950">
                <button
                  onClick={() => setOpenFaq(isOpen ? null : index)}
                  className="w-full text-left p-3 flex items-center justify-between text-xs font-semibold text-slate-200 hover:bg-slate-900"
                >
                  <span>{faq.q}</span>
                  {isOpen ? <ChevronUp className="w-4 h-4 text-cyan-400 shrink-0" /> : <ChevronDown className="w-4 h-4 text-slate-500 shrink-0" />}
                </button>
                {isOpen && (
                  <div className="p-3 pt-0 text-xs text-slate-400 leading-relaxed border-t border-slate-850">
                    {faq.a}
                  </div>
                )}
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
};
