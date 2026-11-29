def generate(rng, h):
    NAMES = ["a", "b", "bc", "home", "x_1", "Dir", "...", "....", ".a", "a.", "..b", "_", "9", "a..b"]

    def path(parts, p_up, p_dot, p_extra_slash, p_trail):
        out = ""
        for _ in range(parts):
            out += "/" * (1 + (rng.random() < p_extra_slash) * rng.randint(1, 3))
            r = rng.random()
            out += ".." if r < p_up else "." if r < p_up + p_dot else rng.choice(NAMES)
        if rng.random() < p_trail or not out:
            out += "/" * rng.randint(1, 2)
        return out

    tests = [h.case("/"), h.case("//"), h.case("/."), h.case("/.."), h.case("/..."), h.case("/home/"),
             h.case("/home//foo/"), h.case("/a/./b/../../c/"), h.case("/a/../../b/../c//.//"), h.case("/a//b////c/d//././/.."),
             h.case("/.../a/../b/c/../d/./"), h.case("/.hidden"), h.case("/a/b/c/../../../.."), h.case("/_/9/A_b.c"),
             h.case("/..a/b../.b./"), h.case("///////")]
    for _ in range(36):
        tests.append(h.case(path(rng.randint(1, 8), rng.choice([0.1, 0.3, 0.5]), 0.15, 0.2, 0.3)))
    for _ in range(8):
        tests.append(h.case(path(rng.randint(50, 500), rng.choice([0.2, 0.4]), 0.1, 0.2, 0.5)[:3000]))
    tests.append(h.stress(h.case(("/a" * 1500)[:3000])))
    tests.append(h.stress(h.case(("/" + "/".join(["x"] * 1000 + [".."] * 499))[:3000])))
    tests.append(h.stress(h.case(path(1200, 0.3, 0.1, 0.3, 1)[:3000])))
    return tests
