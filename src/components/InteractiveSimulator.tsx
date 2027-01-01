import React, { useState, useEffect } from 'react';
import { 
  KeyRound, Activity, ScanEye, CreditCard, DoorClosed, Shield, 
  Bomb, BellRing, Zap, Lock, Unlock, Check, X, AlertTriangle, 
  RefreshCw, Smartphone, Monitor, ChevronRight, Scissors, Flame
} from 'lucide-react';
import { SECURITY_BLOCKS } from '../data/securityBlocks';
import { SecurityBlock, SecurityBlockType, SecurityEventLog } from '../types/securitycraft';
import { sounds } from '../utils/soundEffects';

export const InteractiveSimulator: React.FC = () => {
  const [selectedBlockId, setSelectedBlockId] = useState<SecurityBlockType>('keypad');
  const [clientMode, setClientMode] = useState<'Bedrock' | 'Java'>('Bedrock');
  const [redstonePowered, setRedstonePowered] = useState(false);
  const [eventLogs, setEventLogs] = useState<SecurityEventLog[]>([
    {
      id: 'init-1',
      timestamp: '10:00:00',
      blockType: 'keypad',
      player: 'Player_Alex',
      clientType: 'Bedrock (Geyser)',
      action: 'Opened Keypad Cumulus Modal Form',
      status: 'ARMED',
      details: 'Registered stone button interact via Geyser Form Hook'
    }
  ]);

  // Keypad State
  const [pinInput, setPinInput] = useState('');
  const [configuredPin, setConfiguredPin] = useState('1337');
  const [keypadStatus, setKeypadStatus] = useState<'IDLE' | 'GRANTED' | 'DENIED' | 'LOCKED'>('IDLE');
  const [failedAttempts, setFailedAttempts] = useState(0);

  // Laser State
  const [laserActive, setLaserActive] = useState(true);
  const [laserTripped, setLaserTripped] = useState(false);
  const [playerIsOwner, setPlayerIsOwner] = useState(false);
  const [laserDistance, setLaserDistance] = useState(8);

  // Retinal Scanner State
  const [scanStatus, setScanStatus] = useState<'IDLE' | 'SCANNING' | 'VERIFIED' | 'REJECTED'>('IDLE');

  // Keycard Reader State
  const [selectedCardLevel, setSelectedCardLevel] = useState<number>(3);
  const [requiredReaderLevel, setRequiredReaderLevel] = useState<number>(3);
  const [keycardAuthenticated, setKeycardAuthenticated] = useState<boolean>(true);
  const [keycardStatus, setKeycardStatus] = useState<'IDLE' | 'GRANTED' | 'DENIED'>('IDLE');

  // Reinforced Blocks State
  const [blastTriggered, setBlastTriggered] = useState(false);
  const [toolEquipped, setToolEquipped] = useState<'none' | 'pickaxe' | 'remover'>('none');
  const [reinforceFeedback, setReinforceFeedback] = useState<string | null>(null);

  // Landmine State
  const [mineArmed, setMineArmed] = useState(true);
  const [mineDetonated, setMineDetonated] = useState(false);

  // Alarm State
  const [alarmActive, setAlarmActive] = useState(false);

  const selectedBlock = SECURITY_BLOCKS.find(b => b.type === selectedBlockId) || SECURITY_BLOCKS[0];

  const logEvent = (
    blockType: SecurityBlockType,
    player: string,
    action: string,
    status: SecurityEventLog['status'],
    details: string
  ) => {
    const newLog: SecurityEventLog = {
      id: Math.random().toString(36).substring(7),
      timestamp: new Date().toLocaleTimeString(),
      blockType,
      player,
      clientType: clientMode === 'Bedrock' ? 'Bedrock (Geyser)' : 'Java',
      action,
      status,
      details
    };
    setEventLogs(prev => [newLog, ...prev.slice(0, 19)]);
  };

  // Redstone Pulse Helper
  const triggerRedstone = (durationMs = 3000) => {
    setRedstonePowered(true);
    setTimeout(() => {
      setRedstonePowered(false);
    }, durationMs);
  };

  // 1. KEYPAD LOGIC
  const handleKeypadDigit = (digit: string) => {
    if (keypadStatus === 'LOCKED') return;
    sounds.playClick();
    if (pinInput.length < 8) {
      setPinInput(prev => prev + digit);
    }
  };

  const handleKeypadClear = () => {
    sounds.playClick();
    setPinInput('');
  };

  const handleKeypadLockClear = () => {
    sounds.playClick();
    setRedstonePowered(false);
    setKeypadStatus('IDLE');
    setPinInput('');
    logEvent('keypad', clientMode === 'Bedrock' ? 'Owner_Bedrock' : 'Owner_Java', 'Clicked 🔒 Lock & Clear Whitelist', 'ARMED', 'Wiped unlocked players & whitelist. Door forced shut; code must be re-entered.');
  };

  const handleKeypadSubmit = () => {
    if (keypadStatus === 'LOCKED') return;
    if (pinInput === configuredPin) {
      sounds.playGranted();
      setKeypadStatus('GRANTED');
      setFailedAttempts(0);
      triggerRedstone(3500);
      logEvent('keypad', clientMode === 'Bedrock' ? 'GamerGirl99 (Bedrock)' : 'CrafterJava', 'Submitted PIN: ****', 'GRANTED', 'Correct PIN verified. 60t redstone pulse emitted.');
      setTimeout(() => {
        setKeypadStatus('IDLE');
        setPinInput('');
      }, 3000);
    } else {
      sounds.playDenied();
      setKeypadStatus('DENIED');
      const newAttempts = failedAttempts + 1;
      setFailedAttempts(newAttempts);
      logEvent('keypad', clientMode === 'Bedrock' ? 'GamerGirl99 (Bedrock)' : 'CrafterJava', 'Submitted Invalid PIN', 'DENIED', `Incorrect PIN entered (Attempt ${newAttempts}/5)`);
      if (newAttempts >= 5) {
        setKeypadStatus('LOCKED');
        setTimeout(() => {
          setKeypadStatus('IDLE');
          setFailedAttempts(0);
        }, 8000);
      } else {
        setTimeout(() => {
          setKeypadStatus('IDLE');
          setPinInput('');
        }, 1500);
      }
    }
  };

  // 2. LASER TRIPWIRE LOGIC
  const handleWalkThroughLaser = () => {
    if (!laserActive) return;

    if (playerIsOwner) {
      sounds.playClick();
      logEvent('laser_block', 'Alex (Owner)', 'Crossed Laser Beam', 'GRANTED', 'Player is Owner UUID. Laser beam permitted passage without alarm.');
    } else {
      sounds.playAlarm();
      sounds.playDenied();
      setLaserTripped(true);
      triggerRedstone(4000);
      logEvent('laser_block', 'Intruder_Steve', 'Tripped Laser Beam', 'TRIGGERED', 'Unauthorized entity crossed beam! Dealt 4.0 damage & tripped redstone alarm.');
      setTimeout(() => setLaserTripped(false), 3000);
    }
  };

  // 3. RETINAL SCANNER LOGIC
  const handleRetinalScan = (isOwnerScan: boolean) => {
    setScanStatus('SCANNING');
    sounds.playClick();

    setTimeout(() => {
      if (isOwnerScan) {
        sounds.playGranted();
        setScanStatus('VERIFIED');
        triggerRedstone(3000);
        logEvent('retinal_scanner', 'Facility_Director', 'Looked directly into Retinal Scanner', 'GRANTED', 'Biometric UUID match verified. Emitted redstone pulse.');
      } else {
        sounds.playDenied();
        setScanStatus('REJECTED');
        logEvent('retinal_scanner', 'Intruder_Guest', 'Looked directly into Retinal Scanner', 'DENIED', 'Biometric mismatch! Access denied.');
      }

      setTimeout(() => setScanStatus('IDLE'), 2500);
    }, 700);
  };

  // 4. KEYCARD SWIPE LOGIC
  const handleKeycardSwipe = () => {
    sounds.playClick();
    if (!keycardAuthenticated) {
      sounds.playDenied();
      setKeycardStatus('DENIED');
      logEvent('keycard_reader', `Thief (Crafted Lv ${selectedCardLevel})`, `Swiped Unauthenticated Keycard`, 'DENIED', 'Card not authenticated by Reader Owner! Swipe as owner first.');
      setTimeout(() => setKeycardStatus('IDLE'), 2500);
      return;
    }
    if (selectedCardLevel >= requiredReaderLevel) {
      sounds.playGranted();
      setKeycardStatus('GRANTED');
      triggerRedstone(3000);
      logEvent('keycard_reader', `Agent_007 (Card Lv ${selectedCardLevel})`, `Swiped Authenticated Card on Level ${requiredReaderLevel} Reader`, 'GRANTED', 'Signature & clearance verified. Access granted.');
    } else {
      sounds.playDenied();
      setKeycardStatus('DENIED');
      logEvent('keycard_reader', `Guest_Player (Card Lv ${selectedCardLevel})`, `Swiped Card on Level ${requiredReaderLevel} Reader`, 'DENIED', `Insufficient clearance! (Reader requires Level ${requiredReaderLevel})`);
    }

    setTimeout(() => setKeycardStatus('IDLE'), 2500);
  };

  // 5. REINFORCED BLOCKS TEST
  const handleDetonateTnt = () => {
    sounds.playExplosion();
    setBlastTriggered(true);
    logEvent('reinforced_block', 'TNT_Entity', '5x TNT Blast detonated at block face', 'BLOCKED', 'Reinforced Block absorbed 100% blast pressure. Zero block damage.');
    setTimeout(() => setBlastTriggered(false), 2000);
  };

  const handleTestMineBlock = () => {
    if (toolEquipped === 'remover') {
      sounds.playShears();
      setReinforceFeedback('Block safely removed! Universal Block Remover is held by owner.');
      logEvent('reinforced_block', 'Owner_Alex', 'Used Universal Block Remover', 'GRANTED', 'Owner dismantled reinforced block successfully.');
    } else {
      sounds.playDenied();
      setReinforceFeedback('BLOCKED! Reinforced blocks are immune to pickaxes and hand mining.');
      logEvent('reinforced_block', 'Intruder', 'Attempted to break Reinforced Block with Netherite Pickaxe', 'BLOCKED', 'Paper BlockBreakEvent cancelled.');
    }
    setTimeout(() => setReinforceFeedback(null), 3500);
  };

  // 6. LANDMINE TEST
  const handleStepOnMine = () => {
    if (!mineArmed || mineDetonated) return;
    sounds.playExplosion();
    setMineDetonated(true);
    setMineArmed(false);
    logEvent('landmine', 'Careless_Adventurer', 'Stepped on concealed Landmine', 'TRIGGERED', 'Mine detonated! 3.5 blast power dealt to entity.');
  };

  const handleDefuseMine = () => {
    if (!mineArmed || mineDetonated) return;
    sounds.playShears();
    setMineArmed(false);
    logEvent('landmine', 'EOD_Specialist', 'Right-clicked with Wire Cutters (Shears)', 'GRANTED', 'Mine disarmed and dropped safely as item.');
  };

  const handleResetMine = () => {
    sounds.playClick();
    setMineArmed(true);
    setMineDetonated(false);
  };

  // 7. ALARM LOGIC
  const toggleAlarm = () => {
    if (!alarmActive) {
      sounds.playAlarm();
      setAlarmActive(true);
      logEvent('alarm', 'Redstone_Trigger', 'Alarm powered on', 'TRIGGERED', 'Acoustic siren loop initiated (48-block broadcast).');
    } else {
      sounds.playClick();
      setAlarmActive(false);
      logEvent('alarm', 'Control_Switch', 'Alarm powered off', 'ARMED', 'Siren deactivated.');
    }
  };

  return (
    <div className="space-y-6">
      {/* Top Banner & Client Mode Switcher */}
      <div className="bg-slate-900 border border-slate-800 rounded-xl p-4 sm:p-5 flex flex-col md:flex-row md:items-center justify-between gap-4 shadow-xl">
        <div>
          <div className="flex items-center gap-2">
            <h2 className="text-lg font-bold text-slate-100 flex items-center gap-2">
              <Zap className="w-5 h-5 text-cyan-400" />
              Interactive SecurityCraft Sandbox
            </h2>
            <span className="px-2 py-0.5 rounded text-xs font-mono bg-cyan-950 text-cyan-400 border border-cyan-800">
              Live PaperMC Engine
            </span>
          </div>
          <p className="text-xs sm:text-sm text-slate-400 mt-1">
            Test each security block in real-time. Switch between Bedrock (Geyser Cumulus Form) and Java Edition views to see crossplay in action.
          </p>
        </div>

        {/* Client Viewport Selector */}
        <div className="flex items-center gap-2 bg-slate-950 p-1.5 rounded-lg border border-slate-800 self-start md:self-auto">
          <span className="text-xs font-semibold text-slate-400 px-2">Testing As:</span>
          <button
            onClick={() => {
              setClientMode('Bedrock');
              sounds.playClick();
            }}
            className={`flex items-center gap-1.5 px-3 py-1.5 rounded-md text-xs font-semibold transition ${
              clientMode === 'Bedrock'
                ? 'bg-emerald-600 text-white shadow'
                : 'text-slate-400 hover:text-slate-200'
            }`}
          >
            <Smartphone className="w-3.5 h-3.5" />
            <span>Bedrock (Geyser Form)</span>
          </button>
          <button
            onClick={() => {
              setClientMode('Java');
              sounds.playClick();
            }}
            className={`flex items-center gap-1.5 px-3 py-1.5 rounded-md text-xs font-semibold transition ${
              clientMode === 'Java'
                ? 'bg-blue-600 text-white shadow'
                : 'text-slate-400 hover:text-slate-200'
            }`}
          >
            <Monitor className="w-3.5 h-3.5" />
            <span>Java (Chest GUI)</span>
          </button>
        </div>
      </div>

      {/* Block Selector Carousel */}
      <div className="grid grid-cols-2 sm:grid-cols-4 lg:grid-cols-8 gap-2.5">
        {SECURITY_BLOCKS.map(block => {
          const isSelected = block.type === selectedBlockId;
          return (
            <button
              key={block.id}
              onClick={() => {
                setSelectedBlockId(block.type);
                sounds.playClick();
              }}
              className={`p-3 rounded-xl border text-left transition flex flex-col justify-between h-24 ${
                isSelected
                  ? 'bg-cyan-950/60 border-cyan-500 shadow-md shadow-cyan-950/50 ring-1 ring-cyan-500/50'
                  : 'bg-slate-900/80 border-slate-800 hover:border-slate-700 hover:bg-slate-850 text-slate-400'
              }`}
            >
              <div className="flex items-center justify-between">
                <span className={`p-1.5 rounded-lg ${isSelected ? 'bg-cyan-500 text-white' : 'bg-slate-800 text-slate-400'}`}>
                  {block.type === 'keypad' && <KeyRound className="w-4 h-4" />}
                  {block.type === 'laser_block' && <Activity className="w-4 h-4" />}
                  {block.type === 'retinal_scanner' && <ScanEye className="w-4 h-4" />}
                  {block.type === 'keycard_reader' && <CreditCard className="w-4 h-4" />}
                  {block.type === 'reinforced_door' && <DoorClosed className="w-4 h-4" />}
                  {block.type === 'reinforced_block' && <Shield className="w-4 h-4" />}
                  {block.type === 'landmine' && <Bomb className="w-4 h-4" />}
                  {block.type === 'alarm' && <BellRing className="w-4 h-4" />}
                </span>
                <span className="text-[10px] font-mono uppercase text-slate-500">
                  {block.category.split(' ')[0]}
                </span>
              </div>
              <div className="text-xs font-semibold leading-tight text-slate-200 truncate">
                {block.name.split(' (')[0]}
              </div>
            </button>
          );
        })}
      </div>

      {/* Main Simulation Stage */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        {/* Left: Interactive Canvas / Testing Station (7 cols) */}
        <div className="lg:col-span-7 bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-xl flex flex-col">
          {/* Header */}
          <div className="p-4 border-b border-slate-800 bg-slate-950 flex items-center justify-between">
            <div className="flex items-center gap-2.5">
              <div className="p-2 rounded-lg bg-cyan-500/20 text-cyan-300 border border-cyan-500/30">
                {selectedBlock.type === 'keypad' && <KeyRound className="w-5 h-5" />}
                {selectedBlock.type === 'laser_block' && <Activity className="w-5 h-5" />}
                {selectedBlock.type === 'retinal_scanner' && <ScanEye className="w-5 h-5" />}
                {selectedBlock.type === 'keycard_reader' && <CreditCard className="w-5 h-5" />}
                {selectedBlock.type === 'reinforced_door' && <DoorClosed className="w-5 h-5" />}
                {selectedBlock.type === 'reinforced_block' && <Shield className="w-5 h-5" />}
                {selectedBlock.type === 'landmine' && <Bomb className="w-5 h-5" />}
                {selectedBlock.type === 'alarm' && <BellRing className="w-5 h-5" />}
              </div>
              <div>
                <h3 className="font-bold text-slate-100 text-sm sm:text-base">
                  {selectedBlock.name}
                </h3>
                <p className="text-xs text-slate-400">
                  Forge: <code className="text-cyan-400 font-mono">{selectedBlock.forgeOriginalName}</code>
                </p>
              </div>
            </div>

            {/* Redstone Status Indicator */}
            <div className="flex items-center gap-2">
              <div className={`flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-mono font-semibold border ${
                redstonePowered
                  ? 'bg-red-500/20 text-red-400 border-red-500/40 animate-pulse'
                  : 'bg-slate-800 text-slate-400 border-slate-700'
              }`}>
                <Zap className={`w-3.5 h-3.5 ${redstonePowered ? 'text-red-400' : 'text-slate-500'}`} />
                <span>{redstonePowered ? 'REDSTONE: HIGH (15)' : 'REDSTONE: OFF (0)'}</span>
              </div>
            </div>
          </div>

          {/* Interactive Block Playfield */}
          <div className="p-5 sm:p-6 flex-1 flex flex-col justify-center items-center bg-gradient-to-b from-slate-950 via-slate-900 to-slate-950 min-h-[360px] relative overflow-hidden">
            {/* Background grid representing Minecraft stone tiles */}
            <div className="absolute inset-0 opacity-15 bg-[radial-gradient(#38bdf8_1px,transparent_1px)] [background-size:16px_16px]" />

            {/* 1. KEYPAD SIMULATION */}
            {selectedBlock.type === 'keypad' && (
              <div className="w-full max-w-sm flex flex-col items-center z-10 space-y-4">
                {/* Client Mode Representation */}
                {clientMode === 'Bedrock' ? (
                  /* Bedrock Cumulus CustomForm UI */
                  <div className="w-full bg-slate-800 border-2 border-slate-600 rounded-xl p-4 shadow-2xl space-y-3">
                    <div className="flex items-center justify-between border-b border-slate-700 pb-2">
                      <div className="flex items-center gap-2 text-cyan-400 font-bold text-xs uppercase tracking-wider">
                        <Smartphone className="w-4 h-4" />
                        <span>Bedrock Geyser Modal Form</span>
                      </div>
                      <span className="text-[10px] font-mono bg-slate-900 text-slate-400 px-2 py-0.5 rounded">
                        Cumulus API
                      </span>
                    </div>

                    <p className="text-xs text-slate-300">
                      Enter Security Passcode (Default: <strong className="text-cyan-400">{configuredPin}</strong>)
                    </p>

                    {/* Numeric PIN display */}
                    <div className="bg-slate-950 border border-slate-700 rounded-lg p-2.5 flex items-center justify-between">
                      <span className="font-mono text-base tracking-widest text-cyan-300 font-bold">
                        {pinInput ? pinInput.replace(/./g, '• ') : <span className="text-slate-600">Enter PIN...</span>}
                      </span>
                      {pinInput && (
                        <button onClick={handleKeypadClear} className="text-xs text-slate-400 hover:text-red-400">
                          Clear
                        </button>
                      )}
                    </div>

                    {/* Bedrock Numeric Keypad */}
                    <div className="grid grid-cols-3 gap-2">
                      {['1', '2', '3', '4', '5', '6', '7', '8', '9', 'C', '0', 'OK'].map(item => {
                        if (item === 'C') {
                          return (
                            <button
                              key={item}
                              onClick={handleKeypadClear}
                              className="py-2.5 rounded-lg bg-red-950/40 hover:bg-red-900/60 border border-red-800/40 text-red-300 font-bold text-xs"
                            >
                              CLEAR
                            </button>
                          );
                        }
                        if (item === 'OK') {
                          return (
                            <button
                              key={item}
                              onClick={handleKeypadSubmit}
                              className="py-2.5 rounded-lg bg-emerald-600 hover:bg-emerald-500 text-white font-bold text-xs shadow-md shadow-emerald-900/50"
                            >
                              SUBMIT
                            </button>
                          );
                        }
                        return (
                          <button
                            key={item}
                            onClick={() => handleKeypadDigit(item)}
                            className="py-2.5 rounded-lg bg-slate-700 hover:bg-slate-600 text-slate-100 font-mono font-bold text-sm border border-slate-600 transition active:scale-95"
                          >
                            {item}
                          </button>
                        );
                      })}
                    </div>

                    <button
                      onClick={handleKeypadLockClear}
                      className="w-full py-2 rounded-lg bg-rose-950/70 hover:bg-rose-900/70 border border-rose-500/40 text-rose-200 font-bold text-xs flex items-center justify-center gap-1.5 transition"
                    >
                      <Lock className="w-3.5 h-3.5" />
                      <span>Lock Door &amp; Clear Whitelist</span>
                    </button>
                  </div>
                ) : (
                  /* Java Chest Inventory GUI */
                  <div className="w-full bg-[#c6c6c6] border-4 border-[#373737] rounded p-3 text-slate-900 shadow-2xl space-y-2">
                    <div className="flex items-center justify-between font-mono font-bold text-xs border-b-2 border-[#8b8b8b] pb-1">
                      <span>Chest PIN Pad GUI</span>
                      <span className="text-[10px] text-slate-600">PIN: {configuredPin}</span>
                    </div>

                    <div className="bg-[#8b8b8b] p-2 rounded border border-[#373737] text-center font-mono font-bold text-sm text-yellow-300 tracking-widest bg-slate-900">
                      {pinInput ? pinInput.replace(/./g, '* ') : 'CLICK BUTTONS'}
                    </div>

                    <div className="grid grid-cols-3 gap-1.5 pt-1">
                      {['1', '2', '3', '4', '5', '6', '7', '8', '9'].map(num => (
                        <button
                          key={num}
                          onClick={() => handleKeypadDigit(num)}
                          className="py-2 bg-[#dcdcdc] hover:bg-white border-2 border-b-slate-600 border-r-slate-600 border-t-white border-l-white font-mono font-bold text-xs active:border-slate-800"
                        >
                          {num}
                        </button>
                      ))}
                    </div>

                    <div className="flex gap-2 pt-2">
                      <button
                        onClick={handleKeypadClear}
                        className="flex-1 py-1.5 bg-red-200 hover:bg-red-300 border-2 border-slate-600 text-[11px] font-mono font-bold"
                      >
                        CLEAR
                      </button>
                      <button
                        onClick={handleKeypadSubmit}
                        className="flex-1 py-1.5 bg-emerald-300 hover:bg-emerald-400 border-2 border-slate-600 text-[11px] font-mono font-bold"
                      >
                        SUBMIT
                      </button>
                    </div>
                    <button
                      onClick={handleKeypadLockClear}
                      className="w-full py-1.5 bg-rose-300 hover:bg-rose-400 border-2 border-slate-600 text-[11px] font-mono font-bold"
                    >
                      🔒 LOCK &amp; CLEAR WHITELIST
                    </button>
                  </div>
                )}

                {/* Keypad Feedback Notification */}
                {keypadStatus === 'GRANTED' && (
                  <div className="w-full p-2.5 rounded-lg bg-emerald-500/20 border border-emerald-500 text-emerald-300 text-xs flex items-center justify-center gap-2 font-semibold animate-pulse">
                    <Check className="w-4 h-4 text-emerald-400" />
                    <span>Access Granted! Emitting 60-tick redstone pulse.</span>
                  </div>
                )}
                {keypadStatus === 'DENIED' && (
                  <div className="w-full p-2.5 rounded-lg bg-red-500/20 border border-red-500 text-red-300 text-xs flex items-center justify-center gap-2 font-semibold">
                    <X className="w-4 h-4 text-red-400" />
                    <span>Access Denied! Incorrect PIN ({failedAttempts}/5 attempts)</span>
                  </div>
                )}
                {keypadStatus === 'LOCKED' && (
                  <div className="w-full p-2.5 rounded-lg bg-amber-500/20 border border-amber-500 text-amber-300 text-xs flex items-center justify-center gap-2 font-semibold">
                    <AlertTriangle className="w-4 h-4 text-amber-400" />
                    <span>KEYPAD TEMPORARILY LOCKED DOWN (30s)</span>
                  </div>
                )}
              </div>
            )}

            {/* 2. LASER BEAM SIMULATION */}
            {selectedBlock.type === 'laser_block' && (
              <div className="w-full max-w-lg flex flex-col items-center z-10 space-y-6">
                {/* Visual Laser Emitter -> Beam -> Receiver */}
                <div className="w-full bg-slate-950/80 border border-slate-800 rounded-xl p-6 flex flex-col items-center relative">
                  <div className="w-full flex items-center justify-between relative py-6">
                    {/* Emitter Block */}
                    <div className="flex flex-col items-center gap-1 z-10">
                      <div className="w-12 h-12 rounded-lg bg-gradient-to-br from-slate-700 to-slate-900 border-2 border-red-500 flex items-center justify-center shadow-lg shadow-red-500/30">
                        <Activity className="w-6 h-6 text-red-400" />
                      </div>
                      <span className="text-[10px] font-mono text-slate-400">Emitter</span>
                    </div>

                    {/* Laser Beam Particle Line */}
                    <div className="flex-1 relative flex items-center justify-center mx-2">
                      <div className={`w-full h-1.5 rounded-full transition-all duration-300 ${
                        laserTripped
                          ? 'bg-white shadow-[0_0_20px_#ff0000] animate-pulse h-2'
                          : laserActive
                          ? 'bg-red-500 shadow-[0_0_12px_#ef4444]'
                          : 'bg-slate-700 border-dashed'
                      }`} />

                      {/* Moving Particle dots along beam */}
                      {laserActive && !laserTripped && (
                        <div className="absolute inset-0 flex justify-around items-center">
                          <span className="w-2 h-2 rounded-full bg-red-300 animate-ping" />
                          <span className="w-2 h-2 rounded-full bg-red-300 animate-ping delay-100" />
                          <span className="w-2 h-2 rounded-full bg-red-300 animate-ping delay-200" />
                        </div>
                      )}

                      {/* Breach Alert Badge */}
                      {laserTripped && (
                        <div className="absolute -top-7 bg-red-600 text-white font-mono text-[10px] px-2 py-0.5 rounded-full font-bold animate-bounce shadow-lg">
                          BREACH DETECTED!
                        </div>
                      )}
                    </div>

                    {/* Receiver Block */}
                    <div className="flex flex-col items-center gap-1 z-10">
                      <div className={`w-12 h-12 rounded-lg bg-gradient-to-br from-slate-700 to-slate-900 border-2 flex items-center justify-center shadow-lg ${
                        redstonePowered
                          ? 'border-red-400 shadow-red-500/50 bg-red-950/40'
                          : 'border-slate-600'
                      }`}>
                        <Zap className={`w-6 h-6 ${redstonePowered ? 'text-red-400 animate-pulse' : 'text-slate-500'}`} />
                      </div>
                      <span className="text-[10px] font-mono text-slate-400">Receiver</span>
                    </div>
                  </div>

                  {/* Beam Controls & Test Action */}
                  <div className="w-full flex flex-wrap items-center justify-between gap-3 pt-4 border-t border-slate-800 text-xs">
                    <label className="flex items-center gap-2 cursor-pointer text-slate-300">
                      <input
                        type="checkbox"
                        checked={playerIsOwner}
                        onChange={e => setPlayerIsOwner(e.target.checked)}
                        className="rounded bg-slate-800 border-slate-700 text-cyan-500 focus:ring-0"
                      />
                      <span>Simulate as Whitelisted Owner</span>
                    </label>

                    <button
                      onClick={handleWalkThroughLaser}
                      className="px-4 py-2 rounded-lg bg-red-600 hover:bg-red-500 text-white font-semibold transition flex items-center gap-2 shadow-lg shadow-red-900/50"
                    >
                      <ChevronRight className="w-4 h-4" />
                      <span>Walk Player Across Beam</span>
                    </button>
                  </div>
                </div>

                <div className="text-xs text-slate-400 bg-slate-950/50 p-3 rounded-lg border border-slate-800 w-full">
                  <strong className="text-cyan-400">Bedrock Compatibility:</strong> The Paper server calculates player bounding boxes on every tick. Laser particles are broadcast using vanilla <code className="text-slate-300">Particle.DUST</code> which GeyserMC translates to Bedrock wire particles.
                </div>
              </div>
            )}

            {/* 3. RETINAL SCANNER SIMULATION */}
            {selectedBlock.type === 'retinal_scanner' && (
              <div className="w-full max-w-sm flex flex-col items-center z-10 space-y-5">
                {/* Visual Scanner Eye Block */}
                <div className={`w-32 h-32 rounded-2xl bg-gradient-to-b from-slate-800 to-slate-900 border-4 flex flex-col items-center justify-center relative shadow-2xl transition ${
                  scanStatus === 'VERIFIED'
                    ? 'border-emerald-500 shadow-emerald-500/40'
                    : scanStatus === 'REJECTED'
                    ? 'border-red-500 shadow-red-500/40'
                    : scanStatus === 'SCANNING'
                    ? 'border-cyan-400 shadow-cyan-400/40 animate-pulse'
                    : 'border-slate-700'
                }`}>
                  <ScanEye className={`w-14 h-14 transition ${
                    scanStatus === 'VERIFIED' ? 'text-emerald-400' : scanStatus === 'REJECTED' ? 'text-red-400' : 'text-cyan-400'
                  }`} />
                  {scanStatus === 'SCANNING' && (
                    <div className="absolute inset-x-2 h-0.5 bg-cyan-400 animate-[bounce_1s_infinite] shadow-[0_0_8px_#38bdf8]" />
                  )}
                  <span className="text-[10px] font-mono text-slate-400 mt-1 uppercase font-semibold">
                    Biometric Sensor
                  </span>
                </div>

                {/* Scan buttons */}
                <div className="flex gap-3 w-full">
                  <button
                    onClick={() => handleRetinalScan(true)}
                    disabled={scanStatus === 'SCANNING'}
                    className="flex-1 py-2.5 rounded-lg bg-emerald-600 hover:bg-emerald-500 text-white font-semibold text-xs flex items-center justify-center gap-2 shadow"
                  >
                    <Check className="w-4 h-4" />
                    <span>Scan as Owner</span>
                  </button>
                  <button
                    onClick={() => handleRetinalScan(false)}
                    disabled={scanStatus === 'SCANNING'}
                    className="flex-1 py-2.5 rounded-lg bg-red-600 hover:bg-red-500 text-white font-semibold text-xs flex items-center justify-center gap-2 shadow"
                  >
                    <X className="w-4 h-4" />
                    <span>Scan as Intruder</span>
                  </button>
                </div>

                {scanStatus === 'VERIFIED' && (
                  <div className="text-emerald-400 font-semibold text-xs flex items-center gap-1.5 animate-pulse">
                    <Check className="w-4 h-4" />
                    <span>Biometric verified: Alex (UUID 49b7-...)</span>
                  </div>
                )}
                {scanStatus === 'REJECTED' && (
                  <div className="text-red-400 font-semibold text-xs flex items-center gap-1.5">
                    <X className="w-4 h-4" />
                    <span>Unknown facial geometry! Access denied.</span>
                  </div>
                )}
              </div>
            )}

            {/* 4. KEYCARD READER SIMULATION */}
            {selectedBlock.type === 'keycard_reader' && (
              <div className="w-full max-w-sm flex flex-col items-center z-10 space-y-4">
                <div className="w-full bg-slate-950/70 border border-slate-800 rounded-xl p-4 space-y-3">
                  <div className="flex items-center justify-between text-xs">
                    <span className="text-slate-400">Reader Required Clearance:</span>
                    <select
                      value={requiredReaderLevel}
                      onChange={e => setRequiredReaderLevel(Number(e.target.value))}
                      className="bg-slate-900 border border-slate-700 rounded px-2 py-1 text-slate-200 text-xs font-mono"
                    >
                      {[1, 2, 3, 4, 5].map(lvl => (
                        <option key={lvl} value={lvl}>Level {lvl} Clearance</option>
                      ))}
                    </select>
                  </div>

                  <div className="flex items-center justify-between text-xs">
                    <span className="text-slate-400">Keycard in Hand:</span>
                    <div className="flex gap-1">
                      {[1, 2, 3, 4, 5].map(lvl => (
                        <button
                          key={lvl}
                          onClick={() => setSelectedCardLevel(lvl)}
                          className={`w-7 h-7 rounded text-xs font-mono font-bold transition ${
                            selectedCardLevel === lvl
                              ? 'bg-cyan-500 text-white ring-2 ring-cyan-300'
                              : 'bg-slate-800 text-slate-400 hover:bg-slate-700'
                          }`}
                        >
                          L{lvl}
                        </button>
                      ))}
                    </div>
                  </div>

                  <label className="flex items-center gap-2 cursor-pointer text-xs text-slate-300 pt-1">
                    <input
                      type="checkbox"
                      checked={keycardAuthenticated}
                      onChange={e => setKeycardAuthenticated(e.target.checked)}
                      className="rounded bg-slate-800 border-slate-700 text-cyan-500 focus:ring-0"
                    />
                    <span>Card Authenticated by Reader Owner</span>
                  </label>

                  {/* Swipe Action */}
                  <button
                    onClick={handleKeycardSwipe}
                    className="w-full py-2.5 rounded-lg bg-gradient-to-r from-blue-600 to-cyan-600 hover:from-blue-500 hover:to-cyan-500 text-white font-semibold text-xs flex items-center justify-center gap-2 shadow-lg"
                  >
                    <CreditCard className="w-4 h-4" />
                    <span>Swipe Level {selectedCardLevel} Keycard</span>
                  </button>

                  {keycardStatus === 'GRANTED' && (
                    <div className="p-2 rounded bg-emerald-500/20 text-emerald-300 text-xs text-center font-semibold border border-emerald-500/40">
                      ✔ Access Granted! Authenticated Lv {selectedCardLevel} ≥ Lv {requiredReaderLevel}
                    </div>
                  )}
                  {keycardStatus === 'DENIED' && (
                    <div className="p-2 rounded bg-red-500/20 text-red-300 text-xs text-center font-semibold border border-red-500/40">
                      {!keycardAuthenticated
                        ? '✘ Keycard Unauthenticated! Owner must swipe it first.'
                        : `✘ Access Denied! Clearance Lv ${selectedCardLevel} < Lv ${requiredReaderLevel}`}
                    </div>
                  )}
                </div>
              </div>
            )}

            {/* 5. REINFORCED BLOCKS SIMULATION */}
            {(selectedBlock.type === 'reinforced_door' || selectedBlock.type === 'reinforced_block') && (
              <div className="w-full max-w-md flex flex-col items-center z-10 space-y-4">
                <div className={`w-36 h-36 rounded-xl border-4 flex flex-col items-center justify-center shadow-2xl relative transition-all duration-300 ${
                  blastTriggered
                    ? 'border-yellow-400 bg-yellow-950/60 scale-105 shadow-yellow-500/50'
                    : 'border-slate-600 bg-slate-900 shadow-cyan-900/20'
                }`}>
                  <Shield className="w-16 h-16 text-cyan-400" />
                  <span className="text-[11px] font-mono font-bold text-slate-300 mt-1">
                    Reinforced Block
                  </span>
                  <span className="text-[9px] font-mono text-emerald-400">
                    Blast Resistance: ∞
                  </span>

                  {blastTriggered && (
                    <div className="absolute inset-0 flex items-center justify-center bg-red-500/20 rounded-lg animate-ping">
                      <Flame className="w-12 h-12 text-yellow-400" />
                    </div>
                  )}
                </div>

                {/* Tool Selector */}
                <div className="w-full bg-slate-950/80 p-3 rounded-lg border border-slate-800 space-y-2">
                  <div className="flex items-center justify-between text-xs">
                    <span className="text-slate-400">Equipped Tool:</span>
                    <div className="flex gap-1.5">
                      <button
                        onClick={() => setToolEquipped('pickaxe')}
                        className={`px-2.5 py-1 rounded text-xs font-medium ${
                          toolEquipped === 'pickaxe' ? 'bg-amber-600 text-white' : 'bg-slate-800 text-slate-400'
                        }`}
                      >
                        Netherite Pickaxe
                      </button>
                      <button
                        onClick={() => setToolEquipped('remover')}
                        className={`px-2.5 py-1 rounded text-xs font-medium ${
                          toolEquipped === 'remover' ? 'bg-cyan-600 text-white' : 'bg-slate-800 text-slate-400'
                        }`}
                      >
                        Universal Block Remover
                      </button>
                    </div>
                  </div>

                  <div className="flex gap-2 pt-1">
                    <button
                      onClick={handleDetonateTnt}
                      className="flex-1 py-2 rounded-lg bg-red-700 hover:bg-red-600 text-white font-semibold text-xs flex items-center justify-center gap-1.5"
                    >
                      <Flame className="w-4 h-4" />
                      <span>Detonate 5x TNT</span>
                    </button>
                    <button
                      onClick={handleTestMineBlock}
                      className="flex-1 py-2 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-200 font-semibold text-xs flex items-center justify-center gap-1.5 border border-slate-700"
                    >
                      <span>Attempt Mining</span>
                    </button>
                  </div>

                  {reinforceFeedback && (
                    <div className="p-2 rounded bg-slate-900 text-xs text-center font-mono border border-slate-700 text-slate-200">
                      {reinforceFeedback}
                    </div>
                  )}
                </div>
              </div>
            )}

            {/* 6. LANDMINE SIMULATION */}
            {selectedBlock.type === 'landmine' && (
              <div className="w-full max-w-sm flex flex-col items-center z-10 space-y-4">
                <div className={`w-32 h-32 rounded-2xl border-4 flex flex-col items-center justify-center shadow-2xl relative transition ${
                  mineDetonated
                    ? 'border-red-600 bg-red-950/60 shadow-red-500/50'
                    : !mineArmed
                    ? 'border-emerald-600 bg-emerald-950/30'
                    : 'border-amber-600 bg-slate-900 shadow-amber-500/20'
                }`}>
                  <Bomb className={`w-14 h-14 ${mineDetonated ? 'text-red-500 animate-spin' : !mineArmed ? 'text-emerald-400' : 'text-amber-500'}`} />
                  <span className="text-[10px] font-mono mt-1 font-bold text-slate-300">
                    {mineDetonated ? 'DETONATED' : !mineArmed ? 'DEFUSED' : 'ARMED'}
                  </span>
                </div>

                <div className="flex gap-2 w-full">
                  <button
                    onClick={handleStepOnMine}
                    disabled={!mineArmed || mineDetonated}
                    className="flex-1 py-2.5 rounded-lg bg-red-600 hover:bg-red-500 disabled:opacity-50 text-white font-semibold text-xs flex items-center justify-center gap-1.5 shadow"
                  >
                    <span>Step On Mine</span>
                  </button>
                  <button
                    onClick={handleDefuseMine}
                    disabled={!mineArmed || mineDetonated}
                    className="flex-1 py-2.5 rounded-lg bg-emerald-600 hover:bg-emerald-500 disabled:opacity-50 text-white font-semibold text-xs flex items-center justify-center gap-1.5 shadow"
                  >
                    <Scissors className="w-4 h-4" />
                    <span>Use Wire Cutters</span>
                  </button>
                  {(!mineArmed || mineDetonated) && (
                    <button
                      onClick={handleResetMine}
                      className="px-3 py-2.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-200 text-xs border border-slate-700"
                    >
                      <RefreshCw className="w-4 h-4" />
                    </button>
                  )}
                </div>
              </div>
            )}

            {/* 7. ALARM SIMULATION */}
            {selectedBlock.type === 'alarm' && (
              <div className="w-full max-w-sm flex flex-col items-center z-10 space-y-4">
                <div className={`w-36 h-36 rounded-full border-4 flex flex-col items-center justify-center shadow-2xl relative transition-all duration-300 ${
                  alarmActive
                    ? 'border-red-500 bg-red-950/60 shadow-[0_0_30px_#ef4444] animate-pulse'
                    : 'border-slate-700 bg-slate-900'
                }`}>
                  <BellRing className={`w-16 h-16 ${alarmActive ? 'text-red-400 animate-bounce' : 'text-slate-500'}`} />
                  <span className="text-[10px] font-mono font-bold mt-1 text-slate-300">
                    {alarmActive ? 'SIREN ACTIVE' : 'STANDBY'}
                  </span>
                </div>

                <button
                  onClick={toggleAlarm}
                  className={`px-6 py-2.5 rounded-xl font-bold text-xs flex items-center gap-2 shadow-lg transition ${
                    alarmActive
                      ? 'bg-red-600 hover:bg-red-500 text-white shadow-red-900/50'
                      : 'bg-cyan-600 hover:bg-cyan-500 text-white shadow-cyan-900/50'
                  }`}
                >
                  <BellRing className="w-4 h-4" />
                  <span>{alarmActive ? 'Deactivate Alarm Siren' : 'Trigger Security Alarm'}</span>
                </button>
              </div>
            )}
          </div>

          {/* Block Spec Card */}
          <div className="p-4 bg-slate-950 border-t border-slate-800 space-y-2 text-xs">
            <div className="grid grid-cols-1 md:grid-cols-2 gap-3 text-slate-300">
              <div>
                <span className="text-slate-500 block font-semibold">PaperMC Server Implementation:</span>
                <p className="mt-0.5 text-slate-300 leading-relaxed">{selectedBlock.paperImplementation}</p>
              </div>
              <div>
                <span className="text-slate-500 block font-semibold">GeyserMC Bedrock Bridge:</span>
                <p className="mt-0.5 text-emerald-400/90 leading-relaxed">{selectedBlock.bedrockSupport}</p>
              </div>
            </div>
          </div>
        </div>

        {/* Right: Live Security Audit Log & Architecture (5 cols) */}
        <div className="lg:col-span-5 flex flex-col space-y-6">
          {/* Real-time Server Log Console */}
          <div className="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-xl flex flex-col flex-1">
            <div className="p-3.5 border-b border-slate-800 bg-slate-950 flex items-center justify-between">
              <div className="flex items-center gap-2">
                <span className="w-2.5 h-2.5 rounded-full bg-emerald-500 animate-ping" />
                <h3 className="font-mono font-bold text-xs text-slate-200 uppercase tracking-wider">
                  PaperMC Security Event Stream
                </h3>
              </div>
              <button
                onClick={() => setEventLogs([])}
                className="text-[10px] text-slate-500 hover:text-slate-300"
              >
                Clear
              </button>
            </div>

            <div className="p-3 bg-slate-950/80 font-mono text-[11px] space-y-2 max-h-[380px] overflow-y-auto scrollbar-thin flex-1">
              {eventLogs.length === 0 ? (
                <div className="text-slate-600 text-center py-8">
                  No security events yet. Interact with a block to generate logs.
                </div>
              ) : (
                eventLogs.map(log => (
                  <div key={log.id} className="p-2 rounded bg-slate-900/90 border border-slate-800/80 space-y-1">
                    <div className="flex items-center justify-between text-[10px]">
                      <span className="text-slate-500">{log.timestamp}</span>
                      <span className={`px-1.5 py-0.2 rounded font-bold ${
                        log.status === 'GRANTED' ? 'bg-emerald-500/20 text-emerald-400' :
                        log.status === 'DENIED' ? 'bg-red-500/20 text-red-400' :
                        log.status === 'TRIGGERED' ? 'bg-amber-500/20 text-amber-400' :
                        'bg-blue-500/20 text-blue-400'
                      }`}>
                        {log.status}
                      </span>
                    </div>
                    <div className="text-slate-300 font-semibold flex items-center justify-between">
                      <span>{log.player}</span>
                      <span className="text-[10px] text-cyan-400">{log.clientType}</span>
                    </div>
                    <div className="text-slate-400 text-[10px]">{log.action}</div>
                    <div className="text-slate-500 text-[10px] italic">{log.details}</div>
                  </div>
                ))
              )}
            </div>
          </div>

          {/* Quick Crossplay Fact */}
          <div className="bg-gradient-to-br from-indigo-950/40 via-slate-900 to-slate-950 border border-indigo-900/40 rounded-xl p-4 text-xs space-y-2">
            <h4 className="font-bold text-indigo-300 flex items-center gap-1.5">
              <Smartphone className="w-4 h-4 text-cyan-400" />
              How Geyser Crossplay Solves Bedrock
            </h4>
            <p className="text-slate-400 leading-relaxed">
              In Forge, modded GUIs exist as Java bytecode inside the PC client jar. Bedrock devices (iPhones, Switches, Consoles) cannot run Java bytecode. 
              Our PaperMC port sends <strong>Geyser Cumulus Form packets</strong> directly down the Bedrock protocol pipeline, generating 100% native Bedrock UI dialogs without any client install!
            </p>
          </div>
        </div>
      </div>
    </div>
  );
};
