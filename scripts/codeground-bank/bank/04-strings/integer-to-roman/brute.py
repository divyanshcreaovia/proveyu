def solve(n):
    # build the digit forms from the rule (1-3 repeats, 4 = one-five, 5-8 = five plus ones, 9 = one-ten)
    out = ""
    for one, five, ten, unit in (("M", "?", "?", 1000), ("C", "D", "M", 100), ("X", "L", "C", 10), ("I", "V", "X", 1)):
        d = n // unit % 10
        if d == 9:
            out += one + ten
        elif d >= 5:
            out += five + one * (d - 5)
        elif d == 4:
            out += one + five
        else:
            out += one * d
    return out
