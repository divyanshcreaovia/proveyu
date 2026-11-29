def solve(prices):
    # hold: best profit while holding a share; sold: just sold today (cooldown tomorrow); rest: no share, free to buy
    hold, sold, rest = float("-inf"), float("-inf"), 0
    for p in prices:
        hold, sold, rest = max(hold, rest - p), hold + p, max(rest, sold)
    return int(max(sold, rest))
