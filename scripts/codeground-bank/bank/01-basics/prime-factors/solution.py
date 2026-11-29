def solve(n):
    out = []
    i = 2
    while i * i <= n:
        while n % i == 0:
            out.append(i)
            n //= i
        i += 1
    if n > 1:
        out.append(n)
    return out
