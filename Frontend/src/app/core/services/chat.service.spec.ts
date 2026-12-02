import { TestBed } from '@angular/core/testing';
import { HttpClient } from '@angular/common/http';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { ChatService, ChatMessage } from './chat.service';
import { TokenStorageService } from './token-storage.service';
import { FileService } from './file.service';

/** A WebSocket the test drives by hand. */
class FakeSocket {
  static instances: FakeSocket[] = [];
  static readonly CONNECTING = 0; static readonly OPEN = 1; static readonly CLOSING = 2; static readonly CLOSED = 3;
  readyState = FakeSocket.CONNECTING;
  onopen: (() => void) | null = null;
  onclose: (() => void) | null = null;
  onmessage: ((ev: { data: string }) => void) | null = null;
  constructor(readonly url: string) { FakeSocket.instances.push(this); }
  open(): void { this.readyState = FakeSocket.OPEN; this.onopen?.(); }
  drop(): void { this.readyState = FakeSocket.CLOSED; this.onclose?.(); }
  receive(payload: unknown): void { this.onmessage?.({ data: JSON.stringify(payload) }); }
  close(): void { this.readyState = FakeSocket.CLOSED; }
}

describe('ChatService: chat messages and notification pings share one socket', () => {
  let chat: ChatService;
  let socket: FakeSocket;
  let pings: number;
  let incoming: ChatMessage[];

  beforeEach(() => {
    vi.useFakeTimers();
    FakeSocket.instances = [];
    (globalThis as { WebSocket?: unknown }).WebSocket = FakeSocket;
    TestBed.configureTestingModule({
      providers: [
        { provide: HttpClient, useValue: { get: () => of({ data: { totalUnreadCount: 0, senders: [] } }) } },
        { provide: TokenStorageService, useValue: { token: 'jwt', get: (k: string) => (k === 'userId' ? 'me' : null) } },
        { provide: FileService, useValue: {} },
      ],
    });
    chat = TestBed.inject(ChatService);
    pings = 0;
    incoming = [];
    chat.notificationPing.subscribe(() => pings++);
    chat.incoming.subscribe(m => incoming.push(m));
    chat.connect();
    socket = FakeSocket.instances[0];
    socket.open();
  });

  afterEach(() => { chat.disconnect(); vi.useRealTimers(); });

  it('turns a notification.new event into a ping and nothing else', () => {
    socket.receive({ event: 'notification.new' });
    expect(pings).toBe(1);
    expect(incoming).toEqual([]);
    expect(chat.totalUnread()).toBe(0);
  });

  it('still handles chat messages exactly as before', () => {
    socket.receive({ event: 'message.new', payload: { id: 'm1', senderId: 'peer', receiverId: 'me', message: 'hello' } });
    expect(pings).toBe(0);
    expect(incoming.map(m => m.id)).toEqual(['m1']);
    expect(chat.totalUnread()).toBe(1);
    socket.receive({ senderId: 'peer', receiverId: 'me', id: 'm2' }); // a bare message frame, as the server also sends them
    expect(incoming).toHaveLength(2);
    socket.receive({ event: 'message.read', payload: { id: 'm1' } }); // receipts and unknown events are ignored
    socket.receive({ event: 'pong', timestamp: 1 });
    expect(incoming).toHaveLength(2);
    expect(pings).toBe(0);
  });

  it('ignores frames that are not JSON', () => {
    expect(() => socket.onmessage?.({ data: 'not json' })).not.toThrow();
    expect(pings).toBe(0);
  });

  it('pings after a reconnect (to pick up what was missed), but not on the first connection', () => {
    expect(pings).toBe(0); // the first open: the shell has just loaded the notifications itself
    socket.drop();
    vi.advanceTimersByTime(5000); // the existing 5 s auto-reconnect
    const again = FakeSocket.instances[1];
    expect(again).toBeDefined();
    again.open();
    expect(pings).toBe(1);
  });

  it('a deliberate disconnect does not reconnect and the next session starts without a ping', () => {
    chat.disconnect();
    vi.advanceTimersByTime(10_000);
    expect(FakeSocket.instances).toHaveLength(1);
    chat.connect();
    FakeSocket.instances[1].open();
    expect(pings).toBe(0);
  });
});
