LIMIT = 2 ** 31 - 1


def ways(s):
    a, b = 1, 1 if s[0] != "0" else 0
    for i in range(1, len(s)):
        c = (b if s[i] != "0" else 0) + (a if 10 <= int(s[i - 1:i + 1]) <= 26 else 0)
        a, b = b, c
    return b


def digits(rng, n, alphabet):
    s = ""
    for _ in range(n):  # a random digit, replaced by 9 or 0 when it would push the answer past 2^31 - 1
        for c in (rng.choice(alphabet), "9", "0"):
            if ways(s + c) <= LIMIT:
                s += c
                break
    return s


def generate(rng, h):
    hand = ["0", "1", "9", "10", "20", "30", "00", "01", "26", "27", "11", "100", "101", "110", "226", "2101", "1201234",
            "12", "2611055971756562", "1" * 100, "9" * 100, "1" * 99 + "0", "0" + "1" * 99, "10" * 50, "2" * 44 + "0" * 56]
    tests = [h.case(s) for s in hand if ways(s) <= LIMIT]
    for _ in range(30):
        tests.append(h.case(digits(rng, rng.randint(1, 10), rng.choice(["0123456789", "012", "12", "1203456"]))))
    for _ in range(10):
        tests.append(h.case(digits(rng, rng.randint(20, 100), rng.choice(["0123456789", "1123456", "12", "1230"]))))
    # answers near 2^31: a plain recursion visits every decoding one by one
    tests.append(h.stress(h.case("1" * 44 + "3" * 56)))
    tests.append(h.stress(h.case("9" * 56 + "2" * 43 + "1")))
    for _ in range(2):
        s = digits(rng, 100, "1112")
        assert ways(s) > 10 ** 8, ways(s)
        tests.append(h.stress(h.case(s)))
    for t in tests:
        assert len(t) <= 100 and ways(t) <= LIMIT
    return tests
