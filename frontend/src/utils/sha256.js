/**
 * Synchronous SHA-256 hex digest helper for client-side live previews
 * (rotating token simulation and audit-chain integrity verification).
 */
export function sha256Hex(input) {
  function rightRotate(value, amount) {
    return (value >>> amount) | (value << (32 - amount));
  }

  const maxWord = 2 ** 32;
  const msgBytes = new TextEncoder().encode(String(input));
  const bitLength = msgBytes.length * 8;

  const padded = [...msgBytes, 0x80];
  while (padded.length % 64 !== 56) {
    padded.push(0);
  }

  const words = [];
  for (let i = 0; i < padded.length; i++) {
    words[i >> 2] = (words[i >> 2] || 0) | (padded[i] << (((3 - i) % 4) * 8));
  }
  words.push(Math.floor(bitLength / maxWord) >>> 0);
  words.push(bitLength >>> 0);

  const hash = [];
  const k = [];
  const isComposite = {};
  let primeCounter = 0;
  for (let candidate = 2; primeCounter < 64; candidate++) {
    if (!isComposite[candidate]) {
      for (let i = 0; i < 313; i += candidate) {
        isComposite[i] = true;
      }
      if (primeCounter < 8) {
        hash[primeCounter] = (Math.sqrt(candidate) * maxWord) | 0;
      }
      k[primeCounter] = (Math.cbrt(candidate) * maxWord) | 0;
      primeCounter++;
    }
  }

  for (let j = 0; j < words.length; j += 16) {
    const w = words.slice(j, j + 16);
    const oldHash = hash.slice(0);
    for (let i = 0; i < 64; i++) {
      const w15 = w[i - 15] || 0;
      const w2 = w[i - 2] || 0;
      const a = hash[0];
      const e = hash[4];
      const s0 = rightRotate(w15, 7) ^ rightRotate(w15, 18) ^ (w15 >>> 3);
      const s1 = rightRotate(w2, 17) ^ rightRotate(w2, 19) ^ (w2 >>> 10);
      if (i >= 16) {
        w[i] = ((w[i - 16] || 0) + s0 + (w[i - 7] || 0) + s1) | 0;
      }
      const ch = (e & hash[5]) ^ (~e & hash[6]);
      const maj = (a & hash[1]) ^ (a & hash[2]) ^ (hash[1] & hash[2]);
      const sigma0 = rightRotate(a, 2) ^ rightRotate(a, 13) ^ rightRotate(a, 22);
      const sigma1 = rightRotate(e, 6) ^ rightRotate(e, 11) ^ rightRotate(e, 25);
      const t1 = (hash[7] + sigma1 + ch + k[i] + w[i]) | 0;
      const t2 = (sigma0 + maj) | 0;

      hash.unshift((t1 + t2) | 0);
      hash[4] = (hash[4] + t1) | 0;
      hash.pop();
    }
    for (let i = 0; i < 8; i++) {
      hash[i] = (hash[i] + oldHash[i]) | 0;
    }
  }

  return hash
    .map((word) => (word >>> 0).toString(16).padStart(8, "0"))
    .join("");
}
