def solve(n):
    queens = []   # queens[r] = column of the queen in row r

    def safe(r, c):
        return all(qc != c and abs(qc - c) != r - qr for qr, qc in enumerate(queens))

    def place(r):
        if r == n:
            return 1
        total = 0
        for c in range(n):
            if safe(r, c):
                queens.append(c)
                total += place(r + 1)
                queens.pop()
        return total

    return place(0)
