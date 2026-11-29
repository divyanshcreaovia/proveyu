def generate(rng, h):
    L = h.lst

    def pal(n, lo=0, hi=9):
        half = h.ints(rng, n // 2, lo, hi)
        mid = h.ints(rng, n % 2, lo, hi)
        return half + mid + half[::-1]

    def near(n):
        v = pal(n)
        i = rng.randrange(n // 2)
        v[i] = (v[i] + rng.randint(1, 9)) % 10
        return v

    tests = [h.case(L([7, 7])), h.case(L([7, 8])), h.case(L([1, 2, 1])), h.case(L([1, 2, 2, 1])), h.case(L([1, 2, 3, 1])),
             h.case(L([0, 0, 0, 0, 0])), h.case(L([9, 0, 0, 0, 0, 0, 9])), h.case(L([1, 0, 0])), h.case(L([1, 2, 3, 2, 1, 0]))]
    for n in range(2, 22):
        tests.append(h.case(L(pal(n))))
    for n in range(2, 22):
        tests.append(h.case(L(near(n))))
    for _ in range(10):
        tests.append(h.case(L(h.ints(rng, rng.randint(1, 12), 0, 1))))
    for _ in range(8):
        n = rng.randint(100, 1000)
        tests.append(h.case(L(pal(n) if rng.random() < 0.5 else near(n))))
    tests.append(h.stress(h.case(L(pal(5000)))))
    tests.append(h.stress(h.case(L(pal(4999)))))
    v = pal(5000)
    v[2499] = (v[2499] + 1) % 10
    tests.append(h.stress(h.case(L(v))))
    tests.append(h.stress(h.case(L([4] * 5000))))
    return tests
