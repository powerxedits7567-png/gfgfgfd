/**
 * @license
 * SPDX-License-Identifier: Apache-2.0
 */

import React, { useState } from 'react';
import { Navbar } from './components/Navbar';
import { InteractiveSimulator } from './components/InteractiveSimulator';
import { BedrockVsJavaView } from './components/BedrockVsJavaView';
import { CodeExplorer } from './components/CodeExplorer';
import { BedrockCrossplayGuide } from './components/BedrockCrossplayGuide';
import { ConfigGenerator } from './components/ConfigGenerator';
import { Shield, Github, Server, Smartphone, ExternalLink, Heart } from 'lucide-react';

export default function App() {
  const [activeTab, setActiveTab] = useState<'simulator' | 'code' | 'crossplay' | 'guide' | 'config'>('simulator');

  return (
    <div className="min-h-screen bg-slate-950 text-slate-100 flex flex-col font-sans selection:bg-cyan-500 selection:text-white">
      {/* Navigation */}
      <Navbar activeTab={activeTab} setActiveTab={setActiveTab} />

      {/* Main Content Area */}
      <main className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-6 sm:py-8">
        {activeTab === 'simulator' && <InteractiveSimulator />}
        {activeTab === 'crossplay' && <BedrockVsJavaView />}
        {activeTab === 'code' && <CodeExplorer />}
        {activeTab === 'guide' && <BedrockCrossplayGuide />}
        {activeTab === 'config' && <ConfigGenerator />}
      </main>

      {/* Footer */}
      <footer className="border-t border-slate-900 bg-slate-950 py-8 text-xs text-slate-500">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 flex flex-col sm:flex-row items-center justify-between gap-4">
          <div className="flex items-center gap-2">
            <div className="w-6 h-6 rounded bg-cyan-600/30 flex items-center justify-center text-cyan-400">
              <Shield className="w-3.5 h-3.5" />
            </div>
            <span>
              SecurityCraft PaperMC Crossplay Suite • Based on{' '}
              <a
                href="https://github.com/Geforce132/SecurityCraft"
                target="_blank"
                rel="noreferrer"
                className="text-cyan-400 hover:underline font-mono inline-flex items-center gap-1"
              >
                Geforce132/SecurityCraft
                <ExternalLink className="w-3 h-3" />
              </a>
            </span>
          </div>

          <div className="flex items-center gap-4 text-slate-400">
            <span className="flex items-center gap-1">
              <Server className="w-3.5 h-3.5 text-purple-400" /> PaperMC 1.20/1.21
            </span>
            <span className="flex items-center gap-1">
              <Smartphone className="w-3.5 h-3.5 text-emerald-400" /> GeyserMC + Floodgate
            </span>
          </div>
        </div>
      </footer>
    </div>
  );
}
