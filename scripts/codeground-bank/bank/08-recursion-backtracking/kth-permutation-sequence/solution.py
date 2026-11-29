def solve(n, k):
    fact = [1] * (n + 1)
    for i in range(1, n + 1):
        fact[i] = fact[i - 1] * i
    digits = [str(d) for d in range(1, n + 1)]
    k -= 1
    out = []
    for left in range(n, 0, -1):
        idx, k = divmod(k, fact[left - 1])   # each choice of the next digit covers (left - 1)! permutations
        out.append(digits.pop(idx))
    return "".join(out)
