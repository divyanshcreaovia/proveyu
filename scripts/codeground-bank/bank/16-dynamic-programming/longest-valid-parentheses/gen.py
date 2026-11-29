def balanced(rng, n):
    """A random valid parentheses string of even length n."""
    out, opened, left = [], 0, n // 2
    for i in range(n):
        if left and (opened == 0 or rng.random() < 0.5):
            out.append("(")
            opened += 1
            left -= 1
        else:
            out.append(")")
            opened -= 1
    return "".join(out)


def generate(rng, h):
    tests = [h.case(""), h.case("()"), h.case("(()"), h.case(")()())"), h.case("()(())"), h.case("(()())"), h.case("(((("),
             h.case("()()()"), h.case("())()()"), h.case("(()))())("), h.case("((()))(()"), h.case(")(()())(")]
    # small random
    for _ in range(30):
        tests.append(h.case(h.word(rng, rng.randint(1, 12), "()")))
    # medium random: random characters, and valid blocks glued with stray characters
    for _ in range(8):
        tests.append(h.case(h.word(rng, rng.randint(50, 2000), "()")))
    for _ in range(6):
        parts = [balanced(rng, 2 * rng.randint(1, 100)) if rng.random() < 0.7 else rng.choice("()") for _ in range(20)]
        tests.append(h.case("".join(parts)))
    # the largest strings: checking every start (O(n^2)) does not finish in time
    n = 10**5
    tests.append(h.stress(h.case("(" * n)))
    tests.append(h.stress(h.case("(" * (n // 2) + ")" * (n // 2))))
    tests.append(h.stress(h.case("(" + balanced(rng, n - 2) + ")")))
    tests.append(h.stress(h.case("".join("(" if rng.random() < 0.55 else ")" for _ in range(n)))))
    return tests
