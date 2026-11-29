def solve(n):
    digits = []
    m = n
    while True:
        digits.append(m % 10)
        m //= 10
        if m == 0:
            break
    k = len(digits)
    return sum(d ** k for d in digits) == n
