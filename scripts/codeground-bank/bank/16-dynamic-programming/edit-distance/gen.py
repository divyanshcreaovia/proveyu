def mutate(rng, h, s, k, alphabet):
    s = list(s)
    for _ in range(k):
        op = rng.randrange(3)
        if op == 0 or not s:
            s.insert(rng.randint(0, len(s)), rng.choice(alphabet))
        elif op == 1:
            s.pop(rng.randrange(len(s)))
        else:
            s[rng.randrange(len(s))] = rng.choice(alphabet)
    return "".join(s)


def generate(rng, h):
    tests = [h.case("", ""), h.case("a", ""), h.case("", "a"), h.case("abc", "cba"), h.case("ab", "ba"), h.case("abc", "xyz"),
             h.case("a", "aaaa"), h.case("sunday", "saturday"), h.case("abcdef", "azced"), h.case("aaaa", "bbbb"),
             h.case("abcde", "bcdea"), h.case("park", "spake")]
    # small random
    for _ in range(25):
        al = rng.choice(["ab", "abc"])
        tests.append(h.case(h.word(rng, rng.randint(0, 4), al), h.word(rng, rng.randint(0, 4), al)))
    # medium random: random pairs and near-copies
    for _ in range(10):
        al = rng.choice(["ab", "abcd", "abcdefghijklmnopqrstuvwxyz"])
        tests.append(h.case(h.word(rng, rng.randint(5, 200), al), h.word(rng, rng.randint(5, 200), al)))
    for _ in range(8):
        al = rng.choice(["abc", "abcdefghijklmnopqrstuvwxyz"])
        s = h.word(rng, rng.randint(20, 300), al)
        tests.append(h.case(s, mutate(rng, h, s, rng.randint(1, 30), al)))
    # the largest strings: the plain three-way recursion never finishes
    s = h.word(rng, 500, "ab")
    tests.append(h.stress(h.case(s, h.word(rng, 500, "ab"))))
    tests.append(h.stress(h.case(h.word(rng, 500), h.word(rng, 500))))
    tests.append(h.stress(h.case("a" * 500, "b" * 500)))
    tests.append(h.stress(h.case(s, mutate(rng, h, s, 60, "ab")[:500])))
    return tests
