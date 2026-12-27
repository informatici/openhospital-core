/*
 * Open Hospital (www.open-hospital.org)
 * Copyright © 2006-2026 Informatici Senza Frontiere (info@informaticisenzafrontiere.org)
 *
 * Open Hospital is a free and open source software for healthcare data management.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * https://www.gnu.org/licenses/gpl-3.0-standalone.html
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package org.isf.medicalstockward.service;

import java.math.BigDecimal;
import java.util.List;

import org.isf.medicalstockward.model.MedicalWard;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface MedicalStockWardIoOperationRepository extends JpaRepository<MedicalWard, String>, MedicalStockWardIoOperationRepositoryCustom {

	@Query(value = "select medWard from MedicalWard medWard where medWard.id.ward.code = :ward " +
		"and medWard.id.medical.code = :medical and medWard.id.lot.code = :lot")
	MedicalWard findOneWhereCodeAndMedicalAndLot(@Param("ward") String ward, @Param("medical") int medical, @Param("lot") String lot);

	@Query(value = "select medWard from MedicalWard medWard where medWard.id.ward.code = :ward " +
		"and medWard.id.medical.code = :medical")
	MedicalWard findOneWhereCodeAndMedical(@Param("ward") String ward, @Param("medical") int medical);

	@Query(value = "select sum(medWard.in_quantity-medWard.out_quantity) from MedicalWard medWard " +
		"where medWard.id.medical.code=:medical")
	BigDecimal findQuantityInWardWhereMedical(@Param("medical") int medical);

	@Query(value = "select sum(medWard.in_quantity-medWard.out_quantity) from MedicalWard medWard " +
		"where medWard.id.medical.code=:medical and medWard.id.ward.code=:ward")
	BigDecimal findQuantityInWardWhereMedicalAndWard(@Param("medical") int medical, @Param("ward") String ward);

	@Modifying
	@Query(value = "update MedicalWard set in_quantity=in_quantity+:quantity " +
		"where id.ward.code=:ward and id.medical.code=:medical and id.lot.code=:lot")
	void updateInQuantity(@Param("quantity") int quantity, @Param("ward") String ward, @Param("medical") int medical, @Param("lot") String lot);

	@Modifying
	@Query(value = "update MedicalWard set out_quantity=out_quantity+:quantity " +
		"where id.ward.code=:ward and id.medical.code=:medical and id.lot.code=:lot")
	void updateOutQuantity(@Param("quantity") BigDecimal quantity, @Param("ward") String ward, @Param("medical") int medical, @Param("lot") String lot);

	// TODO: OP-1599 Replace native INSERT with JPA entity persistence
	@Modifying
	@Query(value = "INSERT INTO OH_MEDICALDSRWARD (MDSRWRD_WRD_ID_A, MDSRWRD_MDSR_ID, MDSRWRD_IN_QTI, MDSRWRD_OUT_QTI, MDSRWRD_LT_ID_A, MDSRWRD_LOCK) VALUES (?, ?, ?, '0', ?, 0)", nativeQuery = true)
	void insertMedicalWard(@Param("ward") String ward, @Param("medical") int medical, @Param("quantity") int quantity, @Param("lot") String lot);

	@Query(value = "select medWard from MedicalWard medWard where medWard.id.ward.code=:ward")
	List<MedicalWard> findAllWhereWard(@Param("ward") String wordCode);

	@Query(value = "select medWard from MedicalWard medWard where medWard.id.ward.code=:ward and medWard.id.medical.code = :medical")
	List<MedicalWard> findAllWhereWardAndMedical(@Param("ward") String wardId, @Param("medical") int medId);

}
