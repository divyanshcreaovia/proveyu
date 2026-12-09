import { TestBed } from '@angular/core/testing';
import { Observable, of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { CAMERA_PROCTOR_CONFIG, CameraProctor, DEFAULT_CAMERA_PROCTOR_CONFIG, FaceEngine, PROCTOR_ENGINES, ProctorEngines, headPose, micVadFrom } from './camera-proctor';
import { AiKind, PrepService, ProctorStatus } from '../services/prep.service';

/** A media track that can be "ended" like a real one. */
class FakeTrack extends EventTarget {
  readyState: 'live' | 'ended' = 'live';
  enabled = true;
  constructor(readonly kind: 'video' | 'audio') { super(); }
  stop = vi.fn<() => void>(() => { this.readyState = 'ended'; });
}
class FakeStream {
  constructor(readonly tracks: FakeTrack[]) {}
  getTracks() { return this.tracks; }
  getVideoTracks() { return this.tracks.filter(t => t.kind === 'video'); }
  getAudioTracks() { return this.tracks.filter(t => t.kind === 'audio'); }
}

const status = (over: Partial<ProctorStatus> = {}): ProctorStatus => ({
  tabSwitches: 0, maxWarnings: 2, warningsLeft: 2, autoSubmitted: false, aiWarnings: 1, maxAiWarnings: 5, flagged: false, recorded: true, ...over,
});

describe('CameraProctor (AI proctoring)', () => {
  let cam: CameraProctor;
  let send: ReturnType<typeof vi.fn<(id: string, e: { kind: AiKind }) => Observable<ProctorStatus>>>;
  let face: FaceEngine & { close: ReturnType<typeof vi.fn<() => void>> };
  let voiceDestroy: ReturnType<typeof vi.fn<() => void>>;
  let onSpeech: ((ms: number) => void) | null;
  let stream: FakeStream;

  beforeEach(() => {
    vi.useFakeTimers();
    send = vi.fn((_id: string, _e: { kind: AiKind }) => of(status()));
    face = { detect: vi.fn(() => ({ faces: 1, yaw: 0, pitch: 0 })), close: vi.fn<() => void>() };
    voiceDestroy = vi.fn<() => void>();
    onSpeech = null;
    const engines: ProctorEngines = {
      face: async () => face,
      voice: async (_s, _c, cb) => { onSpeech = cb; return { destroy: voiceDestroy }; },
    };
    (globalThis as { MediaStream?: unknown }).MediaStream = class { constructor(public tracks: unknown[] = []) {} };
    TestBed.configureTestingModule({
      providers: [
        { provide: PrepService, useValue: { aiProctorEvent: send } },
        { provide: PROCTOR_ENGINES, useValue: engines },
        { provide: CAMERA_PROCTOR_CONFIG, useValue: { ...DEFAULT_CAMERA_PROCTOR_CONFIG, snapshotWidth: 0 } },
      ],
    });
    cam = TestBed.inject(CameraProctor);
    stream = new FakeStream([new FakeTrack('video'), new FakeTrack('audio')]);
    cam.stream = stream as unknown as MediaStream;
    cam.active.set(true);
  });

  afterEach(() => {
    cam.stop();
    vi.useRealTimers();
  });

  it('maps camera readings to kinds after they last long enough', () => {
    const t0 = 1_000_000;
    expect(cam.evaluate({ faces: 0 }, t0)).toEqual([]);
    expect(cam.evaluate({ faces: 0 }, t0 + 2_900)).toEqual([]);
    expect(cam.evaluate({ faces: 0 }, t0 + 3_000)).toEqual(['NO_FACE']);

    expect(cam.evaluate({ faces: 2 }, t0 + 4_000)).toEqual([]);
    expect(cam.evaluate({ faces: 2 }, t0 + 5_000)).toEqual(['MULTIPLE_FACES']);

    expect(cam.evaluate({ faces: 1, yaw: 45, pitch: 0 }, t0 + 6_000)).toEqual([]);
    expect(cam.evaluate({ faces: 1, yaw: 45, pitch: 0 }, t0 + 9_000)).toEqual(['LOOKING_AWAY']);

    // looking at the screen resets the timer; a tilted head (pitch) also counts as looking away
    expect(cam.evaluate({ faces: 1, yaw: 5, pitch: 5 }, t0 + 30_000)).toEqual([]);
    expect(cam.evaluate({ faces: 1, yaw: 0, pitch: -40 }, t0 + 31_000)).toEqual([]);
    expect(cam.evaluate({ faces: 1, yaw: 0, pitch: -40 }, t0 + 34_000)).toEqual(['LOOKING_AWAY']);
  });

  it('does not report the same kind again within the cooldown', () => {
    const t0 = 5_000_000;
    expect(cam.allowed('VOICE_DETECTED', t0)).toBe(true);
    expect(cam.allowed('VOICE_DETECTED', t0 + 9_999)).toBe(false);
    expect(cam.allowed('NO_FACE', t0 + 1_000)).toBe(true); // another kind is independent
    expect(cam.allowed('VOICE_DETECTED', t0 + 10_000)).toBe(true);

    cam.evaluate({ faces: 0 }, t0 + 20_000);
    expect(cam.evaluate({ faces: 0 }, t0 + 23_000)).toEqual(['NO_FACE']);
    expect(cam.evaluate({ faces: 0 }, t0 + 25_000)).toEqual([]); // still no face, but within 10 s of the last report
    expect(cam.evaluate({ faces: 0 }, t0 + 33_000)).toEqual(['NO_FACE']);
  });

  it('reads yaw and pitch from the face matrix (row- or column-major)', () => {
    const a = 30 * Math.PI / 180;
    // rotation of 30° around Y (head turned), translation (0, 0, -50)
    const row = [Math.cos(a), 0, Math.sin(a), 0, 0, 1, 0, 0, -Math.sin(a), 0, Math.cos(a), -50, 0, 0, 0, 1];
    const col = [Math.cos(a), 0, -Math.sin(a), 0, 0, 1, 0, 0, Math.sin(a), 0, Math.cos(a), 0, 0, 0, -50, 1];
    expect(headPose(row).yaw).toBeCloseTo(30, 0);
    expect(headPose(col).yaw).toBeCloseTo(30, 0);
    expect(Math.abs(headPose(col).pitch)).toBeLessThan(1);
  });

  it('counts warnings from the server, shows a toast and flags over the limit', () => {
    cam.applyStatus('MULTIPLE_FACES', status({ aiWarnings: 3 }));
    expect(cam.warnings()).toBe(3);
    expect(cam.notice()?.text).toBe('Warning 3: More than one face in the camera');
    expect(cam.flagged()).toBe(false);

    cam.applyStatus('NO_FACE', status({ aiWarnings: 6, flagged: true }));
    expect(cam.warnings()).toBe(6);
    expect(cam.flagged()).toBe(true);

    vi.advanceTimersByTime(5_000);
    expect(cam.notice()).toBeNull();

    // a no-op from the server (same kind too soon) changes nothing on screen
    cam.applyStatus('NO_FACE', status({ aiWarnings: 6, recorded: false, flagged: true }));
    expect(cam.notice()).toBeNull();
  });

  it('sends events while running, retries quietly on network errors and stops on 409', async () => {
    await cam.begin('att-1', 0, 5);
    expect(cam.running()).toBe(true);

    send.mockReturnValueOnce(throwError(() => ({ status: 0 }))).mockReturnValueOnce(throwError(() => ({ status: 503 })));
    onSpeech!(1_500);
    await vi.waitFor(() => expect(send).toHaveBeenCalledTimes(1));
    expect(send.mock.calls[0][0]).toBe('att-1');
    expect(send.mock.calls[0][1].kind).toBe('VOICE_DETECTED');
    await vi.advanceTimersByTimeAsync(2_000);
    expect(send).toHaveBeenCalledTimes(2);
    await vi.advanceTimersByTimeAsync(4_000);
    expect(send).toHaveBeenCalledTimes(3); // third try succeeds
    expect(cam.warnings()).toBe(1);

    // short sounds are ignored
    onSpeech!(200);
    await vi.advanceTimersByTimeAsync(20_000);
    expect(send).toHaveBeenCalledTimes(3);

    // the test was submitted: no retry
    send.mockReturnValueOnce(throwError(() => ({ status: 409 })));
    vi.setSystemTime(Date.now() + 60_000);
    onSpeech!(2_000);
    await vi.waitFor(() => expect(send).toHaveBeenCalledTimes(4));
    await vi.advanceTimersByTimeAsync(30_000);
    expect(send).toHaveBeenCalledTimes(4);
  });

  it('reports CAMERA_BLOCKED when the camera track ends', async () => {
    await cam.begin('att-2', 0, 5);
    const video = stream.getVideoTracks()[0];
    video.readyState = 'ended';
    video.dispatchEvent(new Event('ended'));
    await vi.waitFor(() => expect(send).toHaveBeenCalled());
    expect(send.mock.calls[0][1].kind).toBe('CAMERA_BLOCKED');
  });

  it('cleans up everything on stop: loop, models, listeners, tracks', async () => {
    await cam.begin('att-3', 0, 5);
    vi.advanceTimersByTime(2_000);
    cam.stop();
    expect(face.close).toHaveBeenCalled();
    expect(voiceDestroy).toHaveBeenCalled();
    expect(stream.tracks.every(t => t.stop.mock.calls.length === 1)).toBe(true);
    expect(cam.running()).toBe(false);
    expect(cam.active()).toBe(false);
    expect(cam.stream).toBeNull();

    // nothing runs after stop
    const calls = (face.detect as ReturnType<typeof vi.fn>).mock.calls.length;
    vi.advanceTimersByTime(10_000);
    expect((face.detect as ReturnType<typeof vi.fn>).mock.calls.length).toBe(calls);
    cam.stop(); // safe twice
  });

  it('keeps the test going when a model cannot load', async () => {
    const engines = TestBed.inject(PROCTOR_ENGINES);
    engines.face = async () => { throw new Error('no WebGL'); };
    await cam.begin('att-4', 0, 5);
    expect(cam.degraded()).toBe(true);
    expect(cam.degradedText()).toBe('Face check could not start on this computer; the test continues.');
    expect(cam.running()).toBe(true);
    onSpeech!(1_000); // voice still works
    await vi.waitFor(() => expect(send).toHaveBeenCalled());
  });

  it('starts only the checks the college turned on', async () => {
    const engines = TestBed.inject(PROCTOR_ENGINES);
    const faceSpy = vi.spyOn(engines, 'face');
    const voiceSpy = vi.spyOn(engines, 'voice');

    cam.use(false, true); // microphone only
    await cam.begin('att-5', 0, 5);
    expect(faceSpy).not.toHaveBeenCalled();
    expect(voiceSpy).toHaveBeenCalledTimes(1);
    expect(cam.wantsCamera).toBe(false);
    onSpeech!(1_000);
    await vi.waitFor(() => expect(send).toHaveBeenCalled());
    cam.stop();

    cam.stream = new FakeStream([new FakeTrack('video'), new FakeTrack('audio')]) as unknown as MediaStream;
    cam.active.set(true);
    cam.use(true, false); // camera only
    await cam.begin('att-6', 0, 5);
    expect(faceSpy).toHaveBeenCalledTimes(1);
    expect(voiceSpy).toHaveBeenCalledTimes(1); // not started again
  });

  it('asks the browser only for the camera or microphone the college wants', async () => {
    const getUserMedia = vi.fn(async () => stream as unknown as MediaStream);
    (globalThis.navigator as unknown as { mediaDevices: unknown }).mediaDevices = { getUserMedia };
    cam.stop(); // forget the stream of the setup

    cam.use(false, true);
    await cam.acquire();
    expect(getUserMedia).toHaveBeenLastCalledWith(expect.objectContaining({ video: false, audio: expect.anything() }));
    cam.stop();

    cam.use(true, false);
    await cam.acquire();
    expect(getUserMedia).toHaveBeenLastCalledWith(expect.objectContaining({ video: expect.anything(), audio: false }));
  });

  describe('models must be ready before the test starts', () => {
    const makeCam = (engines: ProctorEngines) => {
      TestBed.resetTestingModule();
      TestBed.configureTestingModule({
        providers: [
          { provide: PrepService, useValue: { aiProctorEvent: send } },
          { provide: PROCTOR_ENGINES, useValue: engines },
          { provide: CAMERA_PROCTOR_CONFIG, useValue: { ...DEFAULT_CAMERA_PROCTOR_CONFIG, snapshotWidth: 0 } },
        ],
      });
      const c = TestBed.inject(CameraProctor);
      c.stream = new FakeStream([new FakeTrack('video'), new FakeTrack('audio')]) as unknown as MediaStream;
      c.active.set(true);
      return c;
    };

    it('is not ready until both the face and the voice model have loaded', async () => {
      let releaseFace!: (f: FaceEngine) => void;
      const faceFn = vi.fn(() => new Promise<FaceEngine>(r => { releaseFace = r; }));
      const voiceFn = vi.fn(async () => ({ destroy: voiceDestroy }));
      const c = makeCam({ face: faceFn, voice: voiceFn });
      expect(c.models()).toBe('idle');
      const done = c.prepareModels();
      expect(c.models()).toBe('loading');
      releaseFace(face);
      await expect(done).resolves.toBe(true);
      expect(c.models()).toBe('ready');
      expect(faceFn).toHaveBeenCalledTimes(1);
      expect(voiceFn).toHaveBeenCalledTimes(1);
    });

    it('blocks the start when a model cannot load, and loads only what is missing on retry', async () => {
      let fail = true;
      const faceFn = vi.fn(async () => face);
      const voiceFn = vi.fn(async () => { if (fail) throw new Error('no wasm'); return { destroy: voiceDestroy }; });
      vi.spyOn(console, 'error').mockImplementation(() => undefined);
      const c = makeCam({ face: faceFn, voice: voiceFn });
      await expect(c.prepareModels()).resolves.toBe(false);
      expect(c.models()).toBe('error');
      fail = false;
      await expect(c.prepareModels()).resolves.toBe(true);
      expect(c.models()).toBe('ready');
      expect(faceFn).toHaveBeenCalledTimes(1); // the face model was kept
      expect(voiceFn).toHaveBeenCalledTimes(2);
    });

    it('loads only the model the college turned on', async () => {
      const faceFn = vi.fn(async () => face);
      const voiceFn = vi.fn(async () => ({ destroy: voiceDestroy }));
      const c = makeCam({ face: faceFn, voice: voiceFn });
      c.use(true, false);
      await c.prepareModels();
      expect(faceFn).toHaveBeenCalledTimes(1);
      expect(voiceFn).not.toHaveBeenCalled();
    });

    it('cannot get ready without a camera/microphone stream', async () => {
      const c = makeCam({ face: async () => face, voice: async () => ({ destroy: voiceDestroy }) });
      c.stream = null;
      await expect(c.prepareModels()).resolves.toBe(false);
      expect(c.models()).toBe('error');
    });

    it('begin() reuses the loaded models instead of loading them again', async () => {
      const faceFn = vi.fn(async () => face);
      const voiceFn = vi.fn(async (_s: MediaStream, _c: unknown, cb: (ms: number) => void) => { onSpeech = cb; return { destroy: voiceDestroy }; });
      const c = makeCam({ face: faceFn, voice: voiceFn });
      await c.prepareModels();
      await c.begin('a1');
      expect(faceFn).toHaveBeenCalledTimes(1);
      expect(voiceFn).toHaveBeenCalledTimes(1);
      expect(c.running()).toBe(true);
      expect(c.degraded()).toBe(false);
      // speech heard by the preloaded voice engine now reaches the test
      const seen: string[] = [];
      c.events$.subscribe(e => seen.push(e.kind));
      onSpeech?.(2000);
      expect(seen).toContain('VOICE_DETECTED');
      c.stop();
    });

    it('closes the loaded models when the camera is turned off before the test', async () => {
      const c = makeCam({ face: async () => face, voice: async () => ({ destroy: voiceDestroy }) });
      await c.prepareModels();
      c.stop();
      expect(face.close).toHaveBeenCalled();
      expect(voiceDestroy).toHaveBeenCalled();
      expect(c.models()).toBe('idle');
    });
  });
});

describe('micVadFrom', () => {
  class FakeVad {}
  it('reads a named export (dev server)', () => expect(micVadFrom({ MicVAD: FakeVad })).toBe(FakeVad));
  it('reads it from default (production build of a CommonJS package)', () => expect(micVadFrom({ default: { MicVAD: FakeVad } })).toBe(FakeVad));
  it('says clearly when it is missing', () => expect(() => micVadFrom({ default: {} })).toThrow('MicVAD not found'));
});
