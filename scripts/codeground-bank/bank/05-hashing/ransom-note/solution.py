def solve(ransomNote, magazine):
    have = {}
    for c in magazine:
        have[c] = have.get(c, 0) + 1
    for c in ransomNote:
        if have.get(c, 0) == 0:
            return False
        have[c] -= 1
    return True
