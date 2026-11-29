def solve(matrix):
    # peel the first row, then rotate the rest counter-clockwise, and repeat
    out = []
    m = [row[:] for row in matrix]
    while m:
        out += m[0]
        m = [list(r) for r in zip(*m[1:])][::-1]
    return out
