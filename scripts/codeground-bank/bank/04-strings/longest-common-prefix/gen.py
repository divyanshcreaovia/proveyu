def group(rng, h, k, plen, maxlen, alphabet="abc"):
    prefix = h.word(rng, plen, alphabet)
    out = []
    for _ in range(k):
        extra = rng.randint(0 if plen else 1, max(1, maxlen - plen))
        out.append(prefix + h.word(rng, extra, alphabet))
    return out


def generate(rng, h):
    tests = [["a"], ["z", "z"], ["a", "b"], ["ab", "a"], ["a", "ab"], ["abc", "abd", "abe"], ["abc", "xbc"], ["car", "cart", "carton"],
             ["zzz", "zz", "z", "zzzz"], ["abcde", "abcde", "abcdf"], ["b", "ab"], ["apple", "apply", "ape", "april"]]
    tests = [h.case(t) for t in tests]
    for _ in range(35):
        tests.append(h.case(group(rng, h, rng.randint(1, 6), rng.randint(0, 3), rng.randint(3, 6), rng.choice(["ab", "abc"]))))
    for _ in range(10):
        tests.append(h.case(group(rng, h, rng.randint(10, 200), rng.randint(0, 100), 200)))
    big = "q" * 200
    tests.append(h.stress(h.case([big] * 200)))
    tests.append(h.stress(h.case([big] * 199 + ["q" * 199 + "r"])))
    tests.append(h.stress(h.case(group(rng, h, 200, 150, 200, "ab"))))
    tests.append(h.stress(h.case(["r" + "q" * 199] + [big] * 199)))
    return tests
