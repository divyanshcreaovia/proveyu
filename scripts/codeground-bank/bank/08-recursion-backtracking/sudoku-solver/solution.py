def solve(board):
    g = [row[:] for row in board]
    rows = [0] * 9
    cols = [0] * 9
    boxes = [0] * 9
    empty = []
    for r in range(9):
        for c in range(9):
            d = g[r][c]
            if d:
                bit = 1 << d
                rows[r] |= bit
                cols[c] |= bit
                boxes[r // 3 * 3 + c // 3] |= bit
            else:
                empty.append((r, c, r // 3 * 3 + c // 3))
    ALL = 0x3FE

    def fill(k):
        if k == len(empty):
            return True
        # pick the empty cell with the fewest candidates (swap it to position k)
        best, best_cnt, best_mask = k, 10, 0
        for i in range(k, len(empty)):
            r, c, b = empty[i]
            m = ALL & ~(rows[r] | cols[c] | boxes[b])
            cnt = bin(m).count("1")
            if cnt < best_cnt:
                best, best_cnt, best_mask = i, cnt, m
                if cnt <= 1:
                    break
        if best_cnt == 0:
            return False
        empty[k], empty[best] = empty[best], empty[k]
        r, c, b = empty[k]
        m = best_mask
        while m:
            bit = m & -m
            m ^= bit
            rows[r] |= bit
            cols[c] |= bit
            boxes[b] |= bit
            if fill(k + 1):
                g[r][c] = bit.bit_length() - 1
                return True
            rows[r] ^= bit
            cols[c] ^= bit
            boxes[b] ^= bit
        empty[k], empty[best] = empty[best], empty[k]
        return False

    fill(0)
    return g
