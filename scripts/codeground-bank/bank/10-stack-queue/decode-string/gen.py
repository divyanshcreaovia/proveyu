import re


def _decoded_len(s):
    while "[" in s:
        s = re.sub(r"(\d+)\[([a-z]*)\]", lambda m: m.group(2) * int(m.group(1)), s)
        if len(s) > 10 ** 6:
            return 10 ** 7
    return len(s)


def _random(rng, depth, kmax):
    parts = []
    for _ in range(rng.randint(1, 3)):
        if depth > 0 and rng.random() < 0.6:
            parts.append("%d[%s]" % (rng.randint(1, kmax), _random(rng, depth - 1, kmax)))
        else:
            parts.append(_word(rng, rng.randint(1, 3)))
    return "".join(parts)


def _word(rng, n):
    return "".join(rng.choice("abcxyz") for _ in range(n))


def _ok(s):
    return 1 <= len(s) <= 100 and _decoded_len(s) <= 10 ** 5


def generate(rng, h):
    fixed = ["a", "1[a]", "300[z]", "ab2[c]de", "2[a]2[b]2[c]", "3[2[2[ab]c]]", "1[1[1[1[x]]]]",
             "10[a]", "100[ab]", "12[xy3[z]]", "abc3[d]ef4[g]h", "2[a3[b4[c]]]d", "9[8[7[6[5[a]]]]]"]
    tests = [h.case(s) for s in fixed]
    seen = set(fixed)
    while len(tests) < 50:
        s = _random(rng, rng.randint(1, 3), rng.choice([3, 9, 30]))
        if s not in seen and _ok(s):
            seen.add(s)
            tests.append(h.case(s))
    while len(tests) < 62:
        s = _random(rng, rng.randint(2, 5), rng.choice([5, 20, 300]))
        if s not in seen and _ok(s) and _decoded_len(s) >= 1000:
            seen.add(s)
            tests.append(h.case(s))
    big = ["300[300[a]]", "4[5[5[4[5[5[4[ab]]]]]]]", "2[" * 15 + "ab" + "]" * 15, "3[a]300[b300[c]]",
           "300[" + "xyz" * 31 + "q]"]
    for s in big:
        assert _ok(s), s
        tests.append(h.stress(h.case(s)))
    return tests
