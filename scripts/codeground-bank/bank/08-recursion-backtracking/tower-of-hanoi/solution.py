def solve(n):
    moves = []

    def move(k, src, dst, via):
        if k == 0:
            return
        move(k - 1, src, via, dst)
        moves.append([src, dst])
        move(k - 1, via, dst, src)

    move(n, 1, 3, 2)
    return moves
