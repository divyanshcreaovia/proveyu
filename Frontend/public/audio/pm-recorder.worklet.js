/* Audio worklet of the AI interview recorder (src/app/features/student/interview/wav-recorder.ts).
   It is a real file of the app, not a blob: URL, because the server's Content-Security-Policy only runs scripts from this site.
   nginx caches .js files for a long time: rename this file if you change it. */
class PmRecorder extends AudioWorkletProcessor {
  process(inputs) {
    const ch = inputs[0] && inputs[0][0];
    if (ch) this.port.postMessage(ch.slice(0));
    return true;
  }
}
registerProcessor('pm-recorder', PmRecorder);
