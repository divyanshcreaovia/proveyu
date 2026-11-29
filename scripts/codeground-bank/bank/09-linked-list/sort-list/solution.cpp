ListNode* solve(ListNode* head) {
    int n = 0;
    for (ListNode* p = head; p; p = p->next) n++;
    ListNode dummy(0);
    dummy.next = head;
    for (int width = 1; width < n; width *= 2) {
        ListNode* prev = &dummy;
        ListNode* cur = dummy.next;
        while (cur) {
            ListNode* a = cur;
            for (int i = 1; i < width && cur->next; i++) cur = cur->next;
            ListNode* b = cur->next;
            cur->next = nullptr;
            cur = b;
            for (int i = 1; i < width && cur && cur->next; i++) cur = cur->next;
            ListNode* rest = nullptr;
            if (cur) { rest = cur->next; cur->next = nullptr; }
            while (a && b) {
                if (b->val < a->val) { prev->next = b; b = b->next; }
                else { prev->next = a; a = a->next; }
                prev = prev->next;
            }
            prev->next = a ? a : b;
            while (prev->next) prev = prev->next;
            cur = rest;
        }
    }
    return dummy.next;
}
