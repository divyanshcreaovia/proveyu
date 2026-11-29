def solve(s, numRows):
    n = len(s)
    if numRows == 1 or numRows >= n:
        return s
    cycle = 2 * numRows - 2
    out = []
    for r in range(numRows):
        for k in range(r, n, cycle):
            out.append(s[k])
            other = k + cycle - 2 * r
            if 0 < r < numRows - 1 and other < n:
                out.append(s[other])
    return "".join(out)
