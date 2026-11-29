def generate(rng, h):
    m = lambda r, c: [[(i * c + j) % 201 - 100 for j in range(c)] for i in range(r)]
    tests = [h.case([[5]]), h.case([[1, 2]]), h.case([[1], [2]]), h.case(m(2, 2)), h.case(m(3, 3)), h.case(m(3, 4)),
             h.case(m(4, 3)), h.case(m(2, 5)), h.case(m(5, 2)), h.case(m(1, 7)), h.case(m(7, 1)), h.case(m(4, 4)),
             h.case(m(5, 5)), h.case([[-100, 100], [100, -100]]), h.case(m(3, 6))]
    for _ in range(35):
        r, c = rng.randint(1, 7), rng.randint(1, 7)
        tests.append(h.case(h.matrix(rng, r, c, -100, 100)))
    for _ in range(10):
        r, c = rng.randint(1, 100), rng.randint(1, 100)
        tests.append(h.case(h.matrix(rng, r, c, -100, 100)))
    tests.append(h.stress(h.case(h.matrix(rng, 100, 100, -100, 100))))
    tests.append(h.stress(h.case(h.matrix(rng, 100, 99, -100, 100))))
    tests.append(h.stress(h.case(h.matrix(rng, 1, 100, -100, 100))))
    tests.append(h.stress(h.case(h.matrix(rng, 100, 1, -100, 100))))
    return tests
