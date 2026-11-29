vector<string> solve(string digits) {
    static const string keys[10] = {"", "", "abc", "def", "ghi", "jkl", "mno", "pqrs", "tuv", "wxyz"};
    vector<string> out = {""};
    for (char d : digits) {            // extend every string by each letter of the next digit
        vector<string> next;
        for (const string& s : out)
            for (char c : keys[d - '0']) next.push_back(s + c);
        out.swap(next);
    }
    return out;
}
