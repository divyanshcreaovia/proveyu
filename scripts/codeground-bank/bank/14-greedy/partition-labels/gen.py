def generate(rng, h):
    tests = [h.case("a"), h.case("aa"), h.case("ab"), h.case("aba"), h.case("abab"), h.case("abcabc"), h.case("ababcbacadefegdehijhklij"),
             h.case("eccbbbbdec"), h.case("abcdefghijklmnopqrstuvwxyz"), h.case("zyxwvutsrqponmlkjihgfedcbaa"), h.case("abba"),
             h.case("aabbccdd"), h.case("abcda")]
    for _ in range(40):
        n = rng.randint(1, 12)
        tests.append(h.case(h.word(rng, n, "abcdefghijklmnopqrstuvwxyz"[:rng.choice([2, 4, 8, 26])])))
    for _ in range(8):
        # blocks of disjoint alphabets, so the answer has several parts
        letters = list("abcdefghijklmnopqrstuvwxyz")
        rng.shuffle(letters)
        s, k = "", 0
        while k < 26 and len(s) < 400:
            m = rng.randint(1, 4)
            s += h.word(rng, rng.randint(1, 30), "".join(letters[k:k + m]))
            k += m
        tests.append(h.case(s))
    alphabet = "abcdefghijklmnopqrstuvwxyz"
    tests.append(h.stress(h.case(h.word(rng, 500))))
    tests.append(h.stress(h.case("".join(c * 19 for c in alphabet) + "a" * 6)))
    tests.append(h.stress(h.case("".join(c * 19 for c in alphabet) + "z" * 6)))
    tests.append(h.stress(h.case("a" * 500)))
    return tests
