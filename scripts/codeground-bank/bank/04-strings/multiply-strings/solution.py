def solve(a, b):
    if a == "0" or b == "0":
        return "0"
    m, n = len(a), len(b)
    res = [0] * (m + n)
    for i in range(m - 1, -1, -1):
        da = ord(a[i]) - 48
        carry = 0
        for j in range(n - 1, -1, -1):
            cur = res[i + j + 1] + da * (ord(b[j]) - 48) + carry
            res[i + j + 1] = cur % 10
            carry = cur // 10
        res[i] += carry
    k = 0
    while k < len(res) - 1 and res[k] == 0:
        k += 1
    return "".join(map(str, res[k:]))
