import fs from 'fs';
import path from 'path';
import { execSync } from 'child_process';
import { SOURCE_FILES } from '../src/data/sourceCodeFiles';

const projectDir = path.resolve(process.cwd(), 'SecurityCraft-Paper');
const publicDir = path.resolve(process.cwd(), 'public');

console.log('Writing project files into:', projectDir);
if (!fs.existsSync(projectDir)) {
  fs.mkdirSync(projectDir, { recursive: true });
}
if (!fs.existsSync(publicDir)) {
  fs.mkdirSync(publicDir, { recursive: true });
}

for (const file of SOURCE_FILES) {
  const filePath = path.join(projectDir, file.path);
  const dir = path.dirname(filePath);
  if (!fs.existsSync(dir)) {
    fs.mkdirSync(dir, { recursive: true });
  }
  fs.writeFileSync(filePath, file.content, 'utf-8');
  console.log('  -> Wrote', file.path);
}

console.log('\nAll source files written successfully.');
console.log('Checking for javac / java / mvn...');

try {
  const javaVer = execSync('java -version 2>&1').toString();
  console.log('Java version detected:\n' + javaVer);
} catch (e: any) {
  console.log('Java not yet available or failed:', e.message);
}

try {
  const mvnVer = execSync('mvn -version 2>&1').toString();
  console.log('Maven version detected:\n' + mvnVer);
} catch (e: any) {
  console.log('Maven not yet available or failed:', e.message);
}
