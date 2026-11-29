PAIRS = {"(": ")", "[": "]", "{": "}"}


def _balanced(rng, n, opens="([{"):
    out, stack, left = [], [], n // 2
    while left or stack:
        if left and (not stack or rng.random() < 0.5):
            c = rng.choice(opens)
            out.append(c)
            stack.append(c)
            left -= 1
        else:
            out.append(PAIRS[stack.pop()])
    return "".join(out)


def _break(rng, s):
    s = list(s)
    k = rng.randrange(4)
    i = rng.randrange(len(s))
    if k == 0:
        s[i] = rng.choice([c for c in "()[]{}" if c != s[i]])
    elif k == 1:
        del s[i]
    elif k == 2:
        j = rng.randrange(len(s))
        s[i], s[j] = s[j], s[i]
    else:
        s.insert(i, rng.choice("()[]{}"))
    return "".join(s) or "]"


def generate(rng, h):
    tests = [h.case(s) for s in ["]", "{", "()", "[]", "{}", "(]", "[)", "{)", "}{", "([]{})", "([{}])", "([{]})",
                                 "(((", ")))", "[[[]]]]", "{[()()]}[", "{}" * 4 + "(", "([" * 5 + "])" * 5,
                                 "([" * 5 + ")]" * 5]]
    for _ in range(20):
        s = _balanced(rng, 2 * rng.randint(1, 6))
        tests.append(h.case(s if rng.random() < 0.5 else _break(rng, s)))
    for _ in range(6):
        tests.append(h.case("".join(rng.choice("()[]{}") for _ in range(rng.randint(1, 10)))))
    for _ in range(8):
        s = _balanced(rng, 2 * rng.randint(100, 5000))
        tests.append(h.case(s if rng.random() < 0.5 else _break(rng, s)))
    n = 10 ** 5
    deep = _balanced(rng, n, "([{")
    tests.append(h.stress(h.case("".join(rng.choice("([{") for _ in range(n // 2)))))
    left = [rng.choice("([{") for _ in range(n // 2)]
    tests.append(h.stress(h.case("".join(left) + "".join(PAIRS[c] for c in reversed(left)))))
    right = [PAIRS[c] for c in reversed(left)]
    right[-1] = {")": "]", "]": "}", "}": ")"}[right[-1]]
    tests.append(h.stress(h.case("".join(left) + "".join(right))))
    tests.append(h.stress(h.case(deep)))
    return tests
