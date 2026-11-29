def tokens_of(rng, s, al):
    """Pattern tokens that match s: letters, dots, and starred letters / dots that swallow runs."""
    out, i = [], 0
    while i < len(s):
        r = rng.random()
        if r < 0.25:
            k = 0
            while i + k < len(s) and s[i + k] == s[i] and rng.random() < 0.7:
                k += 1
            out.append(s[i] + "*")
            i += k
        elif r < 0.35:
            out.append(".*")
            i += rng.randint(0, len(s) - i)
        elif r < 0.5:
            out.append(".")
            i += 1
        else:
            out.append(s[i])
            i += 1
        if rng.random() < 0.15:
            out.append(rng.choice(al) + "*")  # matches nothing here
    return out


def random_pattern(rng, n, al):
    out = []
    while len("".join(out)) < n:
        out.append(rng.choice([rng.choice(al), ".", rng.choice(al) + "*", ".*"]))
    p = "".join(out)
    return p[:n].rstrip("*") if len(p) > n else p


def generate(rng, h):
    tests = [h.case("", ""), h.case("", "a*"), h.case("", ".*"), h.case("", "a*b*c*"), h.case("", "."), h.case("a", ""),
             h.case("aa", "a"), h.case("ab", ".*"), h.case("aab", "c*a*b"), h.case("mississippi", "mis*is*p*."),
             h.case("mississippi", "mis*is*ip*."), h.case("ab", ".*c"), h.case("aaa", "a*a"), h.case("aaa", "ab*a*c*a"),
             h.case("a", "ab*"), h.case("bbbba", ".*a*a"), h.case("abcd", "d*"), h.case("a" * 20, "a" * 20),
             h.case("a" * 20, "." * 20), h.case("a" * 20, "a*" * 10)]
    # small random: random patterns and patterns built to match (sometimes spoiled)
    seen = set()
    while len(seen) < 60:
        al = rng.choice(["ab", "abc"])
        s = h.word(rng, rng.randint(0, 12), al)
        if rng.random() < 0.4:
            p = random_pattern(rng, rng.randint(0, 12), al)
        else:
            p = "".join(tokens_of(rng, s, al))
            if len(p) > 20:
                continue
            if p and rng.random() < 0.3:
                k = rng.randrange(len(p))
                if p[k] != "*":
                    p = p[:k] + rng.choice(al + ".") + p[k + 1:]
        if (s, p) not in seen:
            seen.add((s, p))
            tests.append(h.case(s, p))
    # the largest sizes: backtracking over how much each star swallows
    tests.append(h.stress(h.case("a" * 20, "a*" * 9 + "b")))
    tests.append(h.stress(h.case("a" * 19 + "b", ".*" * 9 + "c")))
    tests.append(h.stress(h.case("ab" * 10, ".*a.*b.*a.*b.*a.*b.")))
    tests.append(h.stress(h.case("abcabcabcabcabcabcab", "a.*b.*c.*a*b*c*.*ab")))
    return tests
