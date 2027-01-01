// Multi-strategy bulletproof file downloader for Google Chrome & iframe environments

export interface DownloadOptions {
  filename: string;
  url: string;
  mimeType?: string;
}

/**
 * Downloads a file using a multi-strategy approach to bypass Chrome's iframe
 * download restrictions and false-positive .jar executable warnings.
 */
export async function downloadFileSafe(options: DownloadOptions): Promise<{ success: boolean; method: string; error?: string }> {
  const { filename, url, mimeType = 'application/octet-stream' } = options;

  // Strategy 1: Fetch as ArrayBuffer -> Blob -> ObjectURL with explicit click
  try {
    const response = await fetch(url, { cache: 'no-store' });
    if (!response.ok) {
      throw new Error(`Server returned HTTP ${response.status}`);
    }

    const buffer = await response.arrayBuffer();
    const blob = new Blob([buffer], { type: mimeType });
    const blobUrl = URL.createObjectURL(blob);

    const link = document.createElement('a');
    link.href = blobUrl;
    link.download = filename;
    link.style.display = 'none';
    document.body.appendChild(link);
    link.click();

    setTimeout(() => {
      document.body.removeChild(link);
      URL.revokeObjectURL(blobUrl);
    }, 1500);

    return { success: true, method: 'blob-fetch' };
  } catch (err: any) {
    console.warn('Strategy 1 (Blob fetch) failed, trying Strategy 2 (Base64 data URI)...', err);
  }

  // Strategy 2: Base64 Data URI (bypasses iframe sandbox network restrictions)
  try {
    const response = await fetch(url);
    const blob = await response.blob();
    const reader = new FileReader();

    return new Promise((resolve) => {
      reader.onloadend = () => {
        const base64data = reader.result as string;
        const link = document.createElement('a');
        link.href = base64data;
        link.download = filename;
        link.style.display = 'none';
        document.body.appendChild(link);
        link.click();

        setTimeout(() => {
          document.body.removeChild(link);
        }, 1500);

        resolve({ success: true, method: 'base64-data-uri' });
      };

      reader.onerror = () => {
        resolve({ success: false, method: 'base64-data-uri', error: 'FileReader error' });
      };

      reader.readAsDataURL(blob);
    });
  } catch (err: any) {
    console.warn('Strategy 2 (Base64) failed, trying Strategy 3 (Direct anchor)...', err);
  }

  // Strategy 3: Direct standard anchor click
  try {
    const link = document.createElement('a');
    link.href = url;
    link.download = filename;
    link.target = '_blank';
    link.rel = 'noopener noreferrer';
    link.style.display = 'none';
    document.body.appendChild(link);
    link.click();

    setTimeout(() => {
      document.body.removeChild(link);
    }, 1500);

    return { success: true, method: 'direct-anchor' };
  } catch (err: any) {
    return { success: false, method: 'failed', error: err?.message || 'Unknown download error' };
  }
}
