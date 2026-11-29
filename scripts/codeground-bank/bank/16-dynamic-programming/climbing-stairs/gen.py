def generate(rng, h):
    # every n the constraints allow; the largest ones are where plain recursion explodes
    return [h.stress(h.case(n)) if n >= 43 else h.case(n) for n in range(1, 46)]
