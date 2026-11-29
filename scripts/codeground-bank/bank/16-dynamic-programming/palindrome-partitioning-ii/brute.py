def solve(s):
    # pieces[j] = fewest palindromic pieces for s[:j]: the last piece s[i:j] must read the same backwards
    n = len(s)
    pieces = [0] + [n] * n
    for j in range(1, n + 1):
        for i in range(j):
            if s[i:j] == s[i:j][::-1]:
                pieces[j] = min(pieces[j], pieces[i] + 1)
    return pieces[n] - 1
