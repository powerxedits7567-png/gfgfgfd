import React, { useState } from 'react';
import { Shield, Download, Terminal, Server, Smartphone, Monitor, Sparkles, CheckCircle2, ShieldCheck } from 'lucide-react';
import { exportSecurityCraftPaperZip, downloadBlob } from '../utils/zipExporter';
import { DownloadModal } from './DownloadModal';

interface NavbarProps {
  activeTab: 'simulator' | 'code' | 'crossplay' | 'guide' | 'config';
  setActiveTab: (tab: 'simulator' | 'code' | 'crossplay' | 'guide' | 'config') => void;
}

export const Navbar: React.FC<NavbarProps> = ({ activeTab, setActiveTab }) => {
  const [downloading, setDownloading] = useState(false);
  const [downloadSuccess, setDownloadSuccess] = useState(false);
  const [showDownloadModal, setShowDownloadModal] = useState(false);

  const handleDownloadZip = async () => {
    try {
      setDownloading(true);
      const blob = await exportSecurityCraftPaperZip();
      downloadBlob(blob, 'SecurityCraft-Paper-Crossplay.zip');
      setDownloadSuccess(true);
      setTimeout(() => setDownloadSuccess(false), 3000);
    } catch (err) {
      console.error('Download failed', err);
    } finally {
      setDownloading(false);
    }
  };

  return (
    <header className="sticky top-0 z-50 bg-slate-900/95 backdrop-blur border-b border-slate-800 text-slate-100">
      {/* Top Banner: Crossplay Notice */}
      <div className="bg-gradient-to-r from-cyan-950 via-slate-900 to-indigo-950 border-b border-cyan-900/40 px-4 py-1.5 text-xs text-center flex items-center justify-center gap-2 text-cyan-300">
        <Sparkles className="w-3.5 h-3.5 text-cyan-400 shrink-0" />
        <span>
          <strong>Bedrock & Java Crossplay Bridge:</strong> Running Geforce132's SecurityCraft on PaperMC via GeyserMC & Floodgate API. No Forge client required!
        </span>
      </div>

      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        <div className="flex items-center justify-between h-16">
          {/* Logo & Mod Title */}
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-lg bg-gradient-to-br from-cyan-500 to-blue-600 flex items-center justify-center shadow-lg shadow-cyan-500/20 ring-1 ring-cyan-400/30">
              <Shield className="w-6 h-6 text-white" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <span className="font-bold text-base sm:text-lg tracking-wide bg-gradient-to-r from-cyan-400 via-blue-200 to-white bg-clip-text text-transparent">
                  SecurityCraft
                </span>
                <span className="px-2 py-0.5 rounded text-[10px] font-mono font-semibold bg-emerald-500/20 text-emerald-400 border border-emerald-500/30">
                  PaperMC
                </span>
                <span className="hidden sm:inline-block px-2 py-0.5 rounded text-[10px] font-mono font-semibold bg-cyan-500/20 text-cyan-300 border border-cyan-500/30">
                  Geyser Crossplay
                </span>
              </div>
              <p className="text-xs text-slate-400">
                Porting Geforce132's Forge Mod for Paper & Bedrock Compatibility
              </p>
            </div>
          </div>

          {/* Action Buttons: Download Plugin Modal */}
          <div className="flex items-center gap-2">
            <button
              onClick={() => setShowDownloadModal(true)}
              className="flex items-center gap-2 px-4 py-2 rounded-lg text-xs sm:text-sm font-bold transition shadow-md bg-gradient-to-r from-emerald-600 via-teal-600 to-cyan-600 hover:from-emerald-500 hover:to-cyan-500 text-white shadow-emerald-950/50 ring-1 ring-emerald-400/40 active:scale-95"
            >
              <Download className="w-4 h-4 text-emerald-200" />
              <span>Download Plugin (.JAR / .ZIP)</span>
              <span className="hidden lg:inline-block px-1.5 py-0.2 rounded text-[10px] font-mono bg-emerald-900/60 text-emerald-300 border border-emerald-500/30">
                Chrome Fix
              </span>
            </button>
          </div>
        </div>

        {/* Chrome-Safe Download Modal */}
        <DownloadModal isOpen={showDownloadModal} onClose={() => setShowDownloadModal(false)} />

        {/* Navigation Tabs */}
        <div className="flex items-center gap-1 overflow-x-auto py-2 border-t border-slate-800 scrollbar-none text-xs sm:text-sm font-medium">
          <button
            onClick={() => setActiveTab('simulator')}
            className={`flex items-center gap-2 px-3.5 py-1.5 rounded-md transition whitespace-nowrap ${
              activeTab === 'simulator'
                ? 'bg-cyan-500/20 text-cyan-300 border border-cyan-500/40 font-semibold'
                : 'text-slate-400 hover:text-slate-200 hover:bg-slate-800/60'
            }`}
          >
            <Shield className="w-4 h-4 text-cyan-400" />
            <span>Interactive Simulator</span>
          </button>

          <button
            onClick={() => setActiveTab('crossplay')}
            className={`flex items-center gap-2 px-3.5 py-1.5 rounded-md transition whitespace-nowrap ${
              activeTab === 'crossplay'
                ? 'bg-cyan-500/20 text-cyan-300 border border-cyan-500/40 font-semibold'
                : 'text-slate-400 hover:text-slate-200 hover:bg-slate-800/60'
            }`}
          >
            <div className="flex items-center -space-x-1">
              <Monitor className="w-3.5 h-3.5 text-blue-400" />
              <Smartphone className="w-3.5 h-3.5 text-emerald-400" />
            </div>
            <span>Bedrock vs Java Dual GUI</span>
          </button>

          <button
            onClick={() => setActiveTab('code')}
            className={`flex items-center gap-2 px-3.5 py-1.5 rounded-md transition whitespace-nowrap ${
              activeTab === 'code'
                ? 'bg-cyan-500/20 text-cyan-300 border border-cyan-500/40 font-semibold'
                : 'text-slate-400 hover:text-slate-200 hover:bg-slate-800/60'
            }`}
          >
            <Terminal className="w-4 h-4 text-amber-400" />
            <span>Java Source Tree (23 Files)</span>
          </button>

          <button
            onClick={() => setActiveTab('guide')}
            className={`flex items-center gap-2 px-3.5 py-1.5 rounded-md transition whitespace-nowrap ${
              activeTab === 'guide'
                ? 'bg-cyan-500/20 text-cyan-300 border border-cyan-500/40 font-semibold'
                : 'text-slate-400 hover:text-slate-200 hover:bg-slate-800/60'
            }`}
          >
            <Server className="w-4 h-4 text-purple-400" />
            <span>Geyser & Paper Setup Guide</span>
          </button>

          <button
            onClick={() => setActiveTab('config')}
            className={`flex items-center gap-2 px-3.5 py-1.5 rounded-md transition whitespace-nowrap ${
              activeTab === 'config'
                ? 'bg-cyan-500/20 text-cyan-300 border border-cyan-500/40 font-semibold'
                : 'text-slate-400 hover:text-slate-200 hover:bg-slate-800/60'
            }`}
          >
            <Sparkles className="w-4 h-4 text-pink-400" />
            <span>Config & YAML Generator</span>
          </button>
        </div>
      </div>
    </header>
  );
};
