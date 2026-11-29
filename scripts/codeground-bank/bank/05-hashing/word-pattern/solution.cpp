bool solve(string pattern, vector<string>& words) {
    if (pattern.size() != words.size()) return false;
    // letter -> index of its first position; word -> index of its first position: they must agree everywhere
    map<char, int> fl;
    map<string, int> fw;
    for (int i = 0; i < (int) words.size(); i++) {
        int a = fl.count(pattern[i]) ? fl[pattern[i]] : (fl[pattern[i]] = i);
        int b = fw.count(words[i]) ? fw[words[i]] : (fw[words[i]] = i);
        if (a != b) return false;
    }
    return true;
}
