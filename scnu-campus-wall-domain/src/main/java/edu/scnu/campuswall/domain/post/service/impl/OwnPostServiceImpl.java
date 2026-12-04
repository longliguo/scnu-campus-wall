package edu.scnu.campuswall.domain.post.service.impl;

import edu.scnu.campuswall.domain.post.adapter.repository.IOwnPostRepository;
import edu.scnu.campuswall.domain.post.service.IOwnPostService;
import edu.scnu.campuswall.domain.post.model.valobj.OwnPostRecordVO;
import edu.scnu.campuswall.types.paging.PageVO;
import edu.scnu.campuswall.types.paging.Pagination;
import org.springframework.stereotype.Service;

@Service
public class OwnPostServiceImpl implements IOwnPostService {
    private final IOwnPostRepository repository;
    public OwnPostServiceImpl(IOwnPostRepository repository) {
        this.repository = repository;
    }
    public PageVO<OwnPostRecordVO> list(String user, int page, int size) {
        Pagination.offset(page, size);
        return repository.list(user, page, size);
    }
}
