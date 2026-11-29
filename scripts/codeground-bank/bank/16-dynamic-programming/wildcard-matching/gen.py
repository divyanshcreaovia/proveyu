def pattern_of(rng, s, star, quest):
    """A pattern that matches s: some pieces of s become '*', some letters '?'."""
    out, i = [], 0
    while i < len(s):
        if rng.random() < star:
            k = rng.randint(0, min(4, len(s) - i))
            out.append("*")
            i += k
        else:
            out.append("?" if rng.random() < quest else s[i])
            i += 1
    if rng.random() < star:
        out.append("*")
    return "".join(out)


def spoil(rng, p, al):
    if not p:
        return rng.choice(al)
    p = list(p)
    k = rng.randrange(len(p))
    p[k] = rng.choice(al + "?")
    return "".join(p)


def generate(rng, h):
    tests = [h.case("", ""), h.case("", "*"), h.case("", "***"), h.case("", "?"), h.case("a", ""), h.case("", "a"),
             h.case("aa", "a"), h.case("aa", "*"), h.case("cb", "?a"), h.case("adceb", "*a*b"), h.case("acdcb", "a*c?b"),
             h.case("abc", "a?c"), h.case("ab", "?*?"), h.case("a", "?*?"), h.case("abcabc", "*abc"), h.case("abcabd", "*abc"),
             h.case("mississippi", "m??*ss*?i*pi"), h.case("aaaa", "***a"), h.case("b", "*?*?*")]
    # small random (the standard library matcher checks these)
    for _ in range(30):
        s = h.word(rng, rng.randint(0, 8), "ab")
        r = rng.random()
        if r < 0.4:
            p = h.word(rng, rng.randint(0, 8), "ab?*")
        elif r < 0.7:
            p = pattern_of(rng, s, 0.3, 0.2)
        else:
            p = spoil(rng, pattern_of(rng, s, 0.3, 0.2), "ab")
        tests.append(h.case(s, p))
    # medium random
    for _ in range(10):
        al = rng.choice(["ab", "abc", "abcdefghijklmnopqrstuvwxyz"])
        s = h.word(rng, rng.randint(20, 200), al)
        p = pattern_of(rng, s, rng.choice([0.05, 0.2, 0.4]), 0.2)
        if rng.random() < 0.5:
            p = spoil(rng, p, al)
        tests.append(h.case(s, p[:500]))
    # the largest sizes: plain backtracking over what each star swallows never finishes
    tests.append(h.stress(h.case("a" * 500, ("*a" * 250)[:499] + "b")))
    tests.append(h.stress(h.case("a" * 500, "a*" * 249 + "ab")))
    s = h.word(rng, 500, "ab")
    tests.append(h.stress(h.case(s, spoil(rng, pattern_of(rng, s, 0.4, 0.1), "ab")[:500])))
    tests.append(h.stress(h.case("ab" * 250, "*" + "?" * 498 + "*")))
    return tests
