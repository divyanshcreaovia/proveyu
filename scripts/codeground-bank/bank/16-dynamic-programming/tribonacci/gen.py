def generate(rng, h):
    # every n the constraints allow; the largest ones are where plain recursion explodes
    return [h.stress(h.case(n)) if n >= 35 else h.case(n) for n in range(0, 38)]
