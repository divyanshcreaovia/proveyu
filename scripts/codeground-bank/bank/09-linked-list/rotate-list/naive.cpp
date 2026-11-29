ListNode* solve(ListNode* head, int k) {
    if (!head || !head->next) {
        for (long long i = 0; i < k; i++) { volatile int x = 0; (void) x; }
        return head;
    }
    for (long long i = 0; i < k; i++) {
        ListNode* prev = head;
        while (prev->next->next) prev = prev->next;
        ListNode* last = prev->next;
        prev->next = nullptr;
        last->next = head;
        head = last;
    }
    return head;
}
