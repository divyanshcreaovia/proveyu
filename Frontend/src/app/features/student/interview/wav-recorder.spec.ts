import { vi } from 'vitest';
import { RECORDER_WORKLET_URL, WavRecorder } from './wav-recorder';

describe('WavRecorder.open', () => {
  const stop = vi.fn(), close = vi.fn(() => Promise.resolve()), addModule = vi.fn<(url: string) => Promise<void>>();
  const node = () => ({ connect: vi.fn(() => ({ connect: vi.fn() })), disconnect: vi.fn(), port: {}, gain: { value: 1 } });

  beforeEach(() => {
    vi.clearAllMocks();
    vi.stubGlobal('navigator', { mediaDevices: { getUserMedia: vi.fn(async () => ({ getTracks: () => [{ stop }] })) } });
    vi.stubGlobal('AudioContext', class {
      audioWorklet = { addModule };
      destination = {};
      createMediaStreamSource = node;
      createGain = node;
      close = close;
    });
    vi.stubGlobal('AudioWorkletNode', class { port = {}; connect = vi.fn(() => ({ connect: vi.fn() })); disconnect = vi.fn(); });
  });
  afterEach(() => vi.unstubAllGlobals());

  it('loads the worklet from a file of this site, not a blob: URL', async () => {
    addModule.mockResolvedValue();
    const r = new WavRecorder(() => undefined);
    await r.open();
    expect(addModule).toHaveBeenCalledWith(RECORDER_WORKLET_URL);
    expect(RECORDER_WORKLET_URL.startsWith('/')).toBe(true);
    expect(r.ready).toBe(true);
  });

  it('releases the microphone when setup fails, so the next try starts again', async () => {
    addModule.mockRejectedValueOnce(new Error('blocked')).mockResolvedValue();
    const r = new WavRecorder(() => undefined);
    await expect(r.open()).rejects.toThrow('blocked');
    expect(r.ready).toBe(false);
    expect(stop).toHaveBeenCalled();
    await r.open();
    expect(addModule).toHaveBeenCalledTimes(2);
    expect(r.ready).toBe(true);
  });
});
