def ones(x):
    return str(x).count("1")


def solve(n):
    # ones in 0..n, split by the leading digit: 0..n = 0..(10^k - 1) plus the numbers d*10^k + r
    if n < 10:
        return 1 if n >= 1 else 0
    s = str(n)
    k = len(s) - 1
    p = 10 ** k
    lead, rest = int(s[0]), n % p
    full = k * 10 ** (k - 1)  # ones in 0..10^k - 1
    total = lead * full  # the blocks with leading digit 0..lead-1, without counting the leading digit
    if lead > 1:
        total += p  # the whole block with leading digit 1
    else:
        total += rest + 1  # leading 1 for 10^k..n
    return total + solve(rest)
