def solve(n):
    # names of length L are 26^L in number; find the length, then the offset inside that length in plain base 26
    length, before = 1, 0
    while before + 26 ** length < n:
        before += 26 ** length
        length += 1
    off = n - before - 1
    letters = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    out = ""
    for _ in range(length):
        out = letters[off % 26] + out
        off //= 26
    return out
