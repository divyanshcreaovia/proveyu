def generate(rng, h):
    def make(n, shape="random", extra=None, order="shuffle"):
        if shape == "path":
            p = h.perm(rng, n)
            es = [[p[i], p[i + 1]] for i in range(n - 1)]
        elif shape == "star":
            es = [[1, i] for i in range(2, n + 1)]
        else:
            es = h.tree_edges(rng, n, base=1)
        seen = {(min(u, v), max(u, v)) for u, v in es}
        if extra is None:
            while True:
                u, v = rng.sample(range(1, n + 1), 2)
                if (min(u, v), max(u, v)) not in seen:
                    extra = [u, v]
                    break
        es.append(list(extra))
        if order == "shuffle":
            rng.shuffle(es)
        for e in es:
            if rng.random() < 0.5:
                e.reverse()
        return es

    tests = [h.case([[1, 2], [2, 3], [3, 1]]), h.case([[1, 2], [1, 3], [2, 3]]), h.case([[2, 3], [1, 2], [1, 3]]),
             h.case([[1, 2], [2, 3], [3, 4], [4, 1], [1, 5]]), h.case([[1, 2], [2, 3], [3, 4], [1, 4], [4, 5]]),
             h.case([[1, 4], [3, 4], [1, 3], [1, 2], [4, 5]]), h.case([[1, 2], [2, 3], [3, 4], [4, 5], [5, 1]])]
    for _ in range(30):
        tests.append(h.case(make(rng.randint(3, 9))))
    for _ in range(10):
        tests.append(h.case(make(rng.randint(10, 300), rng.choice(["random", "path", "star"]))))
    for n in (1000, 1000):
        tests.append(h.stress(h.case(make(n, "path"))))
    # the cycle closes at the very end of a long path
    es = make(1000, "path", order="keep")
    tests.append(h.stress(h.case(es)))
    tests.append(h.case(make(1000, "star")))
    return tests
