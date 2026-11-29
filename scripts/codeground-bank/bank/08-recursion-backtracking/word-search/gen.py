def generate(rng, h):
    tests = [h.case(["A"], "B"), h.case(["A"], "AA"), h.case(["AB"], "BA"), h.case(["A", "B"], "AB"),
             h.case(["ABC"], "ABC"), h.case(["ABC"], "AC"), h.case(["AA", "AA"], "AAAA"), h.case(["AA", "AA"], "AAAAA"),
             h.case(["ABCDEF"], "FEDCBA"), h.case(["A", "B", "C", "D", "E", "F"], "ABCDEF"),
             h.case(["ABCE", "SFES", "ADEE"], "ABCESEEEFS"), h.case(["CAA", "AAA", "BCD"], "AAB"),
             h.case(["ABCDEF", "LKJIHG", "MNOPQR", "XWVUTS", "YZABCD", "JIHGFE"], "ABCDEFGHIJKLMNO"),
             h.case(["ABCDEF", "LKJIHG", "MNOPQR", "XWVUTS", "YZABCD", "JIHGFE"], "ABCDEFGHIJKLMNP")]

    def path_word(g, length):
        # a word read along a random self-avoiding walk, so the answer is often true
        r, c = rng.randrange(len(g)), rng.randrange(len(g[0]))
        seen, out = {(r, c)}, [g[r][c]]
        while len(out) < length:
            opts = [(a, b) for a, b in ((r + 1, c), (r - 1, c), (r, c + 1), (r, c - 1))
                    if 0 <= a < len(g) and 0 <= b < len(g[0]) and (a, b) not in seen]
            if not opts:
                break
            r, c = rng.choice(opts)
            seen.add((r, c))
            out.append(g[r][c])
        return "".join(out)

    for i in range(44):
        rows, cols = rng.randint(1, 6), rng.randint(1, 6)
        alphabet = rng.choice(["AB", "ABC", "ABCD", "ABCDEFGHIJKLMNOPQRSTUVWXYZ"])
        g = [h.word(rng, cols, alphabet) for _ in range(rows)]
        length = rng.randint(1, min(15, rows * cols))
        w = path_word(g, length)
        if i % 3 == 0:
            w = w[:-1] + rng.choice(alphabet) if len(w) > 1 else rng.choice(alphabet)
        elif i % 3 == 1:
            w = h.word(rng, rng.randint(1, min(8, rows * cols)), alphabet)
        tests.append(h.case(g, w))
    full = ["AAAAAA"] * 6
    tests.append(h.stress(h.case(full, "AAAAAAAAAAAAAAB")))                  # B is missing: every walk is a dead end
    tests.append(h.stress(h.case(full[:5] + ["AAAAAB"], "AAAAAAAAAAAAAAB")))  # start from the rare end
    tests.append(h.stress(h.case(["AAAAAA", "AAAAAA", "AAABAA", "AAAAAA", "AAAAAA", "AAAAAA"], "AAAAAAAAAAAAABB")))
    tests.append(h.stress(h.case(["BAAAAA", "AAAAAA", "AAAAAA", "AAAAAA", "AAAAAA", "AAAAAA"], "AAAAAAAAAAAAAAA")))
    return tests
