import posixpath


def solve(path):
    # normpath does all the work, except that POSIX keeps exactly two leading slashes
    return "/" + posixpath.normpath(path).lstrip("/")
