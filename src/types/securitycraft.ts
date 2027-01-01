export type SecurityBlockType =
  | 'keypad'
  | 'laser_block'
  | 'retinal_scanner'
  | 'keycard_reader'
  | 'reinforced_door'
  | 'reinforced_block'
  | 'landmine'
  | 'alarm'
  | 'bouncing_betty'
  | 'sentry';

export interface SecurityBlock {
  id: string;
  type: SecurityBlockType;
  name: string;
  category: 'Access Control' | 'Perimeter Defense' | 'Surveillance' | 'Reinforcement';
  icon: string;
  forgeOriginalName: string;
  paperImplementation: string;
  bedrockSupport: string;
  description: string;
  defaultConfig: Record<string, any>;
}

export interface SecurityEventLog {
  id: string;
  timestamp: string;
  blockType: SecurityBlockType;
  player: string;
  clientType: 'Java' | 'Bedrock (Geyser)';
  action: string;
  status: 'GRANTED' | 'DENIED' | 'TRIGGERED' | 'ARMED' | 'BLOCKED';
  details: string;
}

export interface SourceFile {
  path: string;
  filename: string;
  language: 'java' | 'xml' | 'yaml' | 'markdown' | 'json';
  category: 'core' | 'listeners' | 'geyser' | 'config' | 'build';
  description: string;
  content: string;
}
