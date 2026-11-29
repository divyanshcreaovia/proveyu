from fnmatch import fnmatchcase


def solve(s, p):
    # the shell-style matcher of the standard library has exactly these rules for letters, ? and *
    return fnmatchcase(s, p)
