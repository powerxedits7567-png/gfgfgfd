import JSZip from 'jszip';
import { SOURCE_FILES } from '../data/sourceCodeFiles';

export async function exportSecurityCraftPaperZip(): Promise<Blob> {
  const zip = new JSZip();

  // Root folder
  const root = zip.folder('SecurityCraft-Paper');
  if (!root) throw new Error('Failed to create zip folder');

  // Add all source files
  for (const file of SOURCE_FILES) {
    root.file(file.path, file.content);
  }

  // Generate downloadable blob
  return await zip.generateAsync({ type: 'blob' });
}

export function downloadBlob(blob: Blob, filename: string) {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  URL.revokeObjectURL(url);
}
