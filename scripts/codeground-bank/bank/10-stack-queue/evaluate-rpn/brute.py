from fractions import Fraction
import math


def solve(tokens):
    # repeatedly replace the first "a b op" with its value
    t = list(tokens)
    while len(t) > 1:
        i = next(i for i, x in enumerate(t) if x in ("+", "-", "*", "/"))
        a, b, op = int(t[i - 2]), int(t[i - 1]), t[i]
        if op == "+":
            v = a + b
        elif op == "-":
            v = a - b
        elif op == "*":
            v = a * b
        else:
            f = Fraction(a, b)
            v = math.floor(f) if f >= 0 else math.ceil(f)
        t[i - 2:i + 1] = [str(v)]
    return int(t[0])
