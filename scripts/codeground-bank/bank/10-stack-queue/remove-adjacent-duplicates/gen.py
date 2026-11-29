def _collapsing(rng, pairs, alphabet):
    # a string that collapses completely: nest and chain pairs at random
    out, stack, left = [], [], pairs
    while left or stack:
        if left and (not stack or rng.random() < 0.5):
            c = rng.choice([x for x in alphabet if not stack or x != stack[-1]] or alphabet)
            out.append(c)
            stack.append(c)
            left -= 1
        else:
            out.append(stack.pop())
    return "".join(out)


def generate(rng, h):
    tests = [h.case(s) for s in ["a", "z", "aa", "ab", "aaa", "aaaa", "abba", "abab", "abccba", "abccbd",
                                 "zyxxyzw", "aabbccdd", "aaaaaaaaab"]]
    for _ in range(25):
        tests.append(h.case(h.word(rng, rng.randint(1, 10), rng.choice(["ab", "abc", "abcd"]))))
    for _ in range(4):
        tests.append(h.case(_collapsing(rng, rng.randint(1, 5), "abc")))
    for _ in range(8):
        n = rng.randint(100, 5000)
        tests.append(h.case(rng.choice([h.word(rng, n, "abc"), _collapsing(rng, n // 2, "ab")])))
    n = 10 ** 5
    half = n // 2
    w = h.word(rng, half, "abcdefghijklmnopqrstuvwxyz")
    w = "".join(c for i, c in enumerate(w) if i == 0 or c != w[i - 1])
    tests.append(h.stress(h.case(w + w[::-1])))
    tests.append(h.stress(h.case(w + w[::-1][:-1] + ("a" if w[0] != "a" else "b"))))
    tests.append(h.stress(h.case(h.word(rng, n, "ab"))))
    tests.append(h.stress(h.case("ab" * half)))
    return tests
