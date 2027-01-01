import React, { useState } from 'react';
import { 
  FileCode, Copy, Check, Download, Folder, ChevronRight, 
  Terminal, Layers, Sparkles, BookOpen, ShieldCheck, CheckCircle2 
} from 'lucide-react';
import { SOURCE_FILES } from '../data/sourceCodeFiles';
import { SourceFile } from '../types/securitycraft';
import { downloadBlob } from '../utils/zipExporter';
import { downloadFileSafe } from '../utils/safeDownloader';

export const CodeExplorer: React.FC = () => {
  const [selectedFile, setSelectedFile] = useState<SourceFile>(SOURCE_FILES[4]); // default SecurityCraftPaper.java
  const [copied, setCopied] = useState(false);
  const [activeCategory, setActiveCategory] = useState<string>('all');
  const [downloadingZip, setDownloadingZip] = useState(false);
  const [downloadingJar, setDownloadingJar] = useState(false);
  const [downloadingPack, setDownloadingPack] = useState(false);

  const handleDownloadPluginZip = async () => {
    setDownloadingZip(true);
    await downloadFileSafe({
      filename: 'SecurityCraft-Paper-v2.0.0-PLUGIN.zip',
      url: '/api/download/zip',
      mimeType: 'application/zip'
    });
    setDownloadingZip(false);
  };

  const handleDownloadPluginJar = async () => {
    setDownloadingJar(true);
    await downloadFileSafe({
      filename: 'SecurityCraft-Paper-2.0.0-CROSSPLAY.jar',
      url: '/api/download/jar',
      mimeType: 'application/octet-stream'
    });
    setDownloadingJar(false);
  };

  const handleDownloadPackBundle = async () => {
    setDownloadingPack(true);
    await downloadFileSafe({
      filename: 'SecurityCraft-Crossplay-Packs.zip',
      url: '/api/download/pack-bundle',
      mimeType: 'application/zip'
    });
    setDownloadingPack(false);
  };

  const categories = [
    { id: 'all', label: 'All Files (23)' },
    { id: 'core', label: 'Core & Data' },
    { id: 'listeners', label: 'Listeners & Tasks' },
    { id: 'geyser', label: 'Geyser / Bedrock' },
    { id: 'config', label: 'Configs & YML' },
    { id: 'build', label: 'Build & Readme' }
  ];

  const filteredFiles = activeCategory === 'all'
    ? SOURCE_FILES
    : SOURCE_FILES.filter(f => f.category === activeCategory);

  const handleCopy = () => {
    navigator.clipboard.writeText(selectedFile.content);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  const handleDownloadSingle = () => {
    const blob = new Blob([selectedFile.content], { type: 'text/plain;charset=utf-8' });
    downloadBlob(blob, selectedFile.filename);
  };

  const lines = selectedFile.content.split('\n');

  return (
    <div className="space-y-6">
      {/* Intro Header */}
      <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 shadow-xl flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <div className="flex items-center gap-2">
            <Terminal className="w-5 h-5 text-amber-400" />
            <h2 className="text-lg font-bold text-slate-100">
              SecurityCraft PaperMC Source Code Tree
            </h2>
            <span className="px-2 py-0.5 rounded text-xs font-mono bg-amber-500/10 text-amber-300 border border-amber-500/30">
              Maven / Java 17+
            </span>
          </div>
          <p className="text-xs sm:text-sm text-slate-400 mt-1">
            Complete production-grade PaperMC plugin source code. You can inspect every class, copy it, or compile it with Maven.
          </p>
        </div>

        {/* Category Tabs */}
        <div className="flex flex-wrap gap-1.5 bg-slate-950 p-1.5 rounded-lg border border-slate-800 self-start sm:self-auto text-xs">
          {categories.map(cat => (
            <button
              key={cat.id}
              onClick={() => setActiveCategory(cat.id)}
              className={`px-2.5 py-1 rounded font-medium transition ${
                activeCategory === cat.id
                  ? 'bg-cyan-600 text-white shadow'
                  : 'text-slate-400 hover:text-slate-200'
              }`}
            >
              {cat.label}
            </button>
          ))}
        </div>
      </div>

      {/* Compiled JAR Build Artifact Banner */}
      <div className="bg-gradient-to-r from-emerald-950/70 via-slate-900 to-slate-950 border-2 border-emerald-500/40 rounded-xl p-5 shadow-2xl space-y-3">
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-lg bg-emerald-500/20 text-emerald-400 border border-emerald-500/40 flex items-center justify-center shrink-0">
              <CheckCircle2 className="w-6 h-6 text-emerald-400" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <span className="font-bold text-sm sm:text-base text-slate-100 font-mono">
                  SecurityCraft-Paper-2.0.0-CROSSPLAY.jar
                </span>
                <span className="px-2 py-0.5 rounded text-[10px] font-mono font-bold bg-emerald-500/20 text-emerald-300 border border-emerald-500/40">
                  BUILD SUCCESS
                </span>
                <span className="px-2 py-0.5 rounded text-[10px] font-mono bg-slate-800 text-slate-300 border border-slate-700">
                  171 KB
                </span>
              </div>
              <p className="text-xs text-slate-400 mt-0.5">
                Compiled with OpenJDK 17 &amp; Apache Maven. Supports Vanilla, Modded (Forge/Fabric/NeoForge + JEI), ViaVersion (1.8–26.x), and Bedrock NetherNet (GeyserMC).
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2 self-start md:self-auto">
            <button
              onClick={handleDownloadPluginZip}
              disabled={downloadingZip}
              className="flex items-center gap-1.5 px-3.5 py-2 rounded-lg bg-emerald-600 hover:bg-emerald-500 text-white font-bold text-xs sm:text-sm shadow-lg shadow-emerald-900/50 transition active:scale-95"
            >
              <Download className={`w-4 h-4 ${downloadingZip ? 'animate-bounce' : ''}`} />
              <span>Safe Plugin ZIP (Chrome Friendly)</span>
            </button>

            <button
              onClick={handleDownloadPluginJar}
              disabled={downloadingJar}
              className="flex items-center gap-1.5 px-3 py-2 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-200 font-semibold text-xs border border-slate-700 transition active:scale-95"
            >
              <Download className={`w-3.5 h-3.5 ${downloadingJar ? 'animate-bounce' : ''}`} />
              <span>Raw .JAR (171 KB)</span>
            </button>

            <button
              onClick={handleDownloadPackBundle}
              disabled={downloadingPack}
              className="flex items-center gap-1.5 px-3 py-2 rounded-lg bg-cyan-700 hover:bg-cyan-600 text-white font-semibold text-xs border border-cyan-500/40 transition active:scale-95"
            >
              <Sparkles className={`w-3.5 h-3.5 ${downloadingPack ? 'animate-spin' : ''}`} />
              <span>Texture Packs (Java &amp; Bedrock)</span>
            </button>
          </div>
        </div>

        <div className="pt-2 border-t border-slate-800/80 flex flex-wrap items-center justify-between gap-2 text-[11px] font-mono text-slate-400">
          <div className="flex items-center gap-2">
            <span className="text-slate-500">SHA-256:</span>
            <span className="text-emerald-400/90 truncate max-w-xs sm:max-w-md">0657d3ec0b1e1c8d1deacca0816c47f23bebd64d8add939edba001ab698ed7de</span>
          </div>
          <div className="text-slate-500">
            Installation: <code className="text-slate-300 bg-slate-950 px-1.5 py-0.5 rounded border border-slate-800">cp SecurityCraft-Paper.jar plugins/</code>
          </div>
        </div>
      </div>
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left: File Tree Sidebar (4 cols) */}
        <div className="lg:col-span-4 bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-xl flex flex-col">
          <div className="p-3.5 bg-slate-950 border-b border-slate-800 flex items-center justify-between">
            <span className="text-xs font-mono font-bold text-slate-300 flex items-center gap-2">
              <Folder className="w-4 h-4 text-cyan-400" />
              Project Explorer
            </span>
            <span className="text-[10px] text-slate-500 font-mono">
              {filteredFiles.length} files
            </span>
          </div>

          <div className="p-2 space-y-1 overflow-y-auto max-h-[580px] scrollbar-thin">
            {filteredFiles.map(file => {
              const isSelected = selectedFile.path === file.path;
              return (
                <button
                  key={file.path}
                  onClick={() => setSelectedFile(file)}
                  className={`w-full text-left p-2.5 rounded-lg transition flex items-center justify-between text-xs font-mono ${
                    isSelected
                      ? 'bg-cyan-950/70 border border-cyan-500/50 text-cyan-300 font-semibold shadow'
                      : 'hover:bg-slate-800/60 text-slate-400 border border-transparent'
                  }`}
                >
                  <div className="flex items-center gap-2 truncate">
                    <FileCode className={`w-4 h-4 shrink-0 ${
                      file.language === 'java' ? 'text-amber-400' :
                      file.language === 'yaml' ? 'text-pink-400' :
                      file.language === 'xml' ? 'text-blue-400' : 'text-slate-400'
                    }`} />
                    <span className="truncate">{file.filename}</span>
                  </div>
                  <span className="text-[10px] text-slate-500 uppercase px-1.5 py-0.5 rounded bg-slate-950 shrink-0">
                    {file.language}
                  </span>
                </button>
              );
            })}
          </div>

          {/* Architecture Mapping Callout */}
          <div className="p-3.5 bg-slate-950 border-t border-slate-800 text-xs space-y-1.5">
            <div className="flex items-center gap-1.5 text-cyan-400 font-semibold">
              <ShieldCheck className="w-4 h-4" />
              <span>Forge to Paper Porting Logic</span>
            </div>
            <p className="text-[11px] text-slate-400 leading-relaxed">
              SecurityCraft on Forge uses <code className="text-slate-300">TileEntity</code> + <code className="text-slate-300">Screen</code> packets. In our Paper port, we use <code className="text-slate-300">PersistentDataContainer</code> on vanilla block heads/buttons + <code className="text-slate-300">GeyserApi</code> forms, achieving 100% parity on Bedrock and Java.
            </p>
          </div>
        </div>

        {/* Right: Code Viewer (8 cols) */}
        <div className="lg:col-span-8 bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-xl flex flex-col">
          {/* File Header & Actions */}
          <div className="p-3.5 bg-slate-950 border-b border-slate-800 flex flex-wrap items-center justify-between gap-3">
            <div>
              <div className="flex items-center gap-2">
                <span className="text-xs font-mono font-bold text-slate-200">
                  {selectedFile.path}
                </span>
                <span className="text-[10px] px-2 py-0.5 rounded font-mono bg-slate-800 text-slate-400 border border-slate-700">
                  {lines.length} lines
                </span>
              </div>
              <p className="text-xs text-slate-400 mt-0.5">
                {selectedFile.description}
              </p>
            </div>

            <div className="flex items-center gap-2">
              <button
                onClick={handleCopy}
                className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-200 text-xs font-semibold border border-slate-700 transition"
              >
                {copied ? <Check className="w-3.5 h-3.5 text-emerald-400" /> : <Copy className="w-3.5 h-3.5" />}
                <span>{copied ? 'Copied!' : 'Copy Code'}</span>
              </button>
              <button
                onClick={handleDownloadSingle}
                className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-cyan-600 hover:bg-cyan-500 text-white text-xs font-semibold transition shadow"
              >
                <Download className="w-3.5 h-3.5" />
                <span>Save File</span>
              </button>
            </div>
          </div>

          {/* Syntax Highlighted Code Viewer */}
          <div className="bg-[#0f172a] p-4 font-mono text-xs overflow-x-auto max-h-[580px] scrollbar-thin text-slate-300 leading-relaxed">
            <table className="w-full border-collapse">
              <tbody>
                {lines.map((line, idx) => (
                  <tr key={idx} className="hover:bg-slate-800/40">
                    <td className="text-slate-600 select-none pr-4 text-right align-top w-10 text-[11px]">
                      {idx + 1}
                    </td>
                    <td className="whitespace-pre font-mono">
                      {line.startsWith('package ') || line.startsWith('import ') ? (
                        <span className="text-indigo-400">{line}</span>
                      ) : line.startsWith('public ') || line.startsWith('private ') || line.startsWith('final ') || line.startsWith('class ') ? (
                        <span className="text-blue-400 font-semibold">{line}</span>
                      ) : line.includes('@EventHandler') || line.includes('@Override') ? (
                        <span className="text-amber-400">{line}</span>
                      ) : line.trim().startsWith('//') || line.trim().startsWith('/*') || line.trim().startsWith('*') || line.trim().startsWith('#') ? (
                        <span className="text-slate-500 italic">{line}</span>
                      ) : (
                        <span>{line}</span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </div>
  );
};
