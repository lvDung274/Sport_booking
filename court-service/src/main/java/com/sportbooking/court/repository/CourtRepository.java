package com.sportbooking.court.repository;

import com.sportbooking.court.entity.Court;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CourtRepository extends JpaRepository<Court, Integer> {

    @EntityGraph(attributePaths = {"courtType", "address"})
    List<Court> findByOwnerIdOrderById(Integer ownerId);

    /** Same owner, name and address, ignoring case and accents. */
    @Query("""
            select count(c) > 0 from Court c join c.address a
            where c.ownerId = :ownerId
              and function('unaccent', lower(c.name)) = function('unaccent', lower(:name))
              and function('unaccent', lower(a.province)) = function('unaccent', lower(:province))
              and function('unaccent', lower(a.district)) = function('unaccent', lower(:district))
              and function('unaccent', lower(a.ward)) = function('unaccent', lower(:ward))
              and function('unaccent', lower(a.street)) = function('unaccent', lower(:street))
            """)
    boolean existsDuplicate(@Param("ownerId") Integer ownerId, @Param("name") String name,
            @Param("province") String province, @Param("district") String district,
            @Param("ward") String ward, @Param("street") String street);

    /** Public search. A type id of 0 and empty strings mean "no filter". */
    @Query("""
            select c from Court c join fetch c.courtType join fetch c.address a
            where c.status = :status
              and (:typeId = 0 or c.courtType.id = :typeId)
              and (:province = '' or cast(function('unaccent', lower(a.province)) as string)
                    like concat('%', cast(function('unaccent', lower(:province)) as string), '%'))
              and (:name = '' or cast(function('unaccent', lower(c.name)) as string)
                    like concat('%', cast(function('unaccent', lower(:name)) as string), '%'))
            order by c.id
            """)
    List<Court> search(@Param("status") String status, @Param("typeId") int typeId,
            @Param("province") String province, @Param("name") String name);
}
