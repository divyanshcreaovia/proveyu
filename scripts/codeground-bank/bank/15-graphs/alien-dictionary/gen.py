def generate(rng, h):
    A = "abcdefghijklmnopqrstuvwxyz"

    def sorted_words(n, k, maxlen, minlen=1):
        letters = rng.sample(A, k)          # the hidden alphabet order
        rank = {c: i for i, c in enumerate(letters)}
        ws = []
        for _ in range(n):
            base = rng.choice(ws) if ws and rng.random() < 0.5 else ""
            w = base[:rng.randint(0, len(base))] + "".join(rng.choice(letters) for _ in range(rng.randint(minlen, maxlen)))
            ws.append(w[:maxlen] if len(w) > maxlen else w)
        ws.sort(key=lambda w: [rank[c] for c in w])
        return ws

    def spoil(ws):
        ws = list(ws)
        if len(ws) >= 2 and rng.random() < 0.5:
            i, j = rng.sample(range(len(ws)), 2)
            ws[i], ws[j] = ws[j], ws[i]
        else:
            i = rng.randrange(len(ws))
            if len(ws[i]) > 1:
                ws.insert(i + 1, ws[i][:rng.randint(1, len(ws[i]) - 1)])
        return ws

    tests = [h.case(["z"]), h.case(["zyx"]), h.case(["abc", "ab"]), h.case(["ab", "abc"]), h.case(["a", "a"]),
             h.case(["b", "a"]), h.case(["z", "x", "z"]), h.case(["wrt", "wrf", "er", "ett", "rftt"]),
             h.case(["ba", "bc", "ac", "cab"]), h.case(["abc", "abc", "abd"]), h.case(["zz", "zy", "yz"])]
    for _ in range(30):
        ws = sorted_words(rng.randint(1, 8), rng.randint(1, 6), rng.randint(1, 5))
        tests.append(h.case(spoil(ws) if rng.random() < 0.3 else ws))
    for _ in range(10):
        ws = sorted_words(rng.randint(10, 99), rng.randint(3, 7), rng.randint(3, 30))
        tests.append(h.case(spoil(ws) if rng.random() < 0.3 else ws))
    tests.append(h.stress(h.case(sorted_words(100, 26, 100, 90))))
    tests.append(h.stress(h.case(sorted_words(100, 26, 100, 100))))
    full = sorted_words(99, 26, 100, 50)
    tests.append(h.stress(h.case(spoil(full))))
    tests.append(h.stress(h.case(["a" * 99 + c for c in A] + ["b" * 100] * 74)))
    return tests
